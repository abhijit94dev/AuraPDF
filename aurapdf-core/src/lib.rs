mod note;

use std::collections::HashMap;
use std::path::Path;
use std::sync::{Arc, Mutex};

use pdfcraft_cos::{Algorithm, CosError, Dict, Document, NewEncryption, Object, PdfString, SaveOptions, write_full};
use pdfcraft_create::{CreateError, ImageResolution, from_images_with_resolution};
use pdfcraft_organize::{OrganizeError, combine, extract_pages};
use pdfcraft_render::{
    OpenError, OutlineItem, PageRenderer, ReadingColors, ReadingParams, RenderConfig, RenderRequest, RequestKind, Tile, inspect,
};

uniffi::setup_scaffolding!();

const APP_PRODUCER: &str = "AuraPDF";

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum AuraError {
    #[error("This PDF is protected by a password")]
    NeedsPassword,
    #[error("Incorrect password")]
    WrongPassword,
    #[error("Invalid PDF: {msg}")]
    InvalidPdf { msg: String },
    #[error("Invalid input: {msg}")]
    InvalidInput { msg: String },
    #[error("I/O error: {msg}")]
    IoError { msg: String },
    #[error("Render error: {msg}")]
    RenderError { msg: String },
}

impl AuraError {
    pub(crate) fn invalid_input(msg: impl Into<String>) -> Self {
        Self::InvalidInput { msg: msg.into() }
    }

    pub(crate) fn invalid_pdf(msg: impl Into<String>) -> Self {
        Self::InvalidPdf { msg: msg.into() }
    }
}

impl From<OpenError> for AuraError {
    fn from(err: OpenError) -> Self {
        match err {
            OpenError::NeedsPassword => Self::NeedsPassword,
            OpenError::WrongPassword => Self::WrongPassword,
            OpenError::Invalid(msg) | OpenError::Unsupported(msg) => Self::InvalidPdf { msg },
        }
    }
}

impl From<CosError> for AuraError {
    fn from(err: CosError) -> Self {
        match err {
            CosError::WrongPassword => Self::WrongPassword,
            other => Self::InvalidPdf { msg: other.to_string() },
        }
    }
}

impl From<CreateError> for AuraError {
    fn from(err: CreateError) -> Self {
        Self::InvalidInput { msg: err.to_string() }
    }
}

impl From<OrganizeError> for AuraError {
    fn from(err: OrganizeError) -> Self {
        Self::InvalidInput { msg: err.to_string() }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum ReadingTheme {
    Light,
    WarmSepia,
    PureDark,
}

impl ReadingTheme {
    fn into_reading_colors(self) -> ReadingColors {
        match self {
            Self::Light => ReadingColors::default(),
            Self::WarmSepia => ReadingColors {
                params: Some(ReadingParams {
                    text: [0x3B, 0x2F, 0x23],
                    background: [0xF4, 0xEC, 0xD8],
                    only_black: false,
                    line_art: true,
                }),
            },
            Self::PureDark => ReadingColors {
                params: Some(ReadingParams {
                    text: [0xEA, 0xEA, 0xEA],
                    background: [0x00, 0x00, 0x00],
                    only_black: false,
                    line_art: true,
                }),
            },
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum PageSizePreset {
    A4,
    Letter,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct PageDimension {
    pub width_pt: f32,
    pub height_pt: f32,
    pub rotation: u16,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct OutlineNode {
    pub title: String,
    pub page: Option<u32>,
    pub children: Vec<OutlineNode>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct DocumentMeta {
    pub title: Option<String>,
    pub page_count: u32,
    pub is_encrypted: bool,
    pub pages: Vec<PageDimension>,
    pub outline: Vec<OutlineNode>,
}

#[derive(Clone, Copy, Debug, uniffi::Record)]
pub struct TileRect {
    pub x: u32,
    pub y: u32,
    pub width: u32,
    pub height: u32,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct RenderedBitmap {
    pub width: u32,
    pub height: u32,
    /// Premultiplied RGBA8 bytes, row-major (ready for Android ARGB_8888 Bitmap.copyPixelsFromBuffer).
    pub rgba_bytes: Vec<u8>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct EncryptionOptions {
    pub user_password: Option<String>,
    pub owner_password: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct ImageInput {
    pub name: String,
    pub bytes: Vec<u8>,
}

fn map_outline(items: &[OutlineItem]) -> Vec<OutlineNode> {
    items
        .iter()
        .map(|item| OutlineNode {
            title: item.title.clone(),
            page: item.page.and_then(|p| u32::try_from(p).ok()),
            children: map_outline(&item.children),
        })
        .collect()
}

fn stamp_producer(doc: &mut Document) {
    let existing = doc.trailer().get(b"Info").and_then(|o| o.as_ref());
    if let Some(info_ref) = existing {
        let _ = doc.update_dict(info_ref, |d| {
            d.set(b"Producer".to_vec(), PdfString::text(APP_PRODUCER));
        });
    } else {
        let mut info = Dict::new();
        info.set(b"Producer".to_vec(), PdfString::text(APP_PRODUCER));
        let r = doc.add(info);
        doc.trailer_mut().set(b"Info".to_vec(), Object::Ref(r));
    }
}

fn apply_encryption_and_save(doc: &mut Document, encryption: Option<EncryptionOptions>) -> Result<Vec<u8>, AuraError> {
    stamp_producer(doc);
    if let Some(enc) = encryption {
        let user = enc.user_password.unwrap_or_default();
        let mut owner = enc.owner_password.unwrap_or_default();
        if user.is_empty() && owner.is_empty() {
            return Err(AuraError::invalid_input("provide a password to encrypt the PDF"));
        }
        let mut seed = [0u8; 32];
        getrandom::fill(&mut seed).map_err(|e| AuraError::IoError { msg: format!("CSPRNG failed: {e}") })?;
        // Ensure distinct owner password if caller only provided a user open password, so owner
        // privileges cannot accidentally collide with an empty or identical password.
        if owner.is_empty() || owner == user {
            let suffix: u64 = u64::from_le_bytes([seed[0], seed[1], seed[2], seed[3], seed[4], seed[5], seed[6], seed[7]]);
            owner = format!("{user}#aura_{suffix:016x}");
        }
        doc.set_encryption(&NewEncryption {
            algorithm: Algorithm::Aes256,
            user_password: &user,
            owner_password: &owner,
            permissions: -1,
            encrypt_metadata: true,
            seed,
        })?;
    }
    Ok(write_full(doc, &SaveOptions::default())?)
}

fn parse_page_ranges(spec: &str, page_count: usize) -> Result<Vec<usize>, AuraError> {
    if page_count == 0 {
        return Err(AuraError::invalid_input("document has no pages"));
    }
    let mut pages = Vec::new();
    for part in spec.split(',').map(str::trim).filter(|s| !s.is_empty()) {
        if let Some((start_s, end_s)) = part.split_once('-') {
            let start: usize = start_s
                .trim()
                .parse()
                .map_err(|_| AuraError::invalid_input(format!("invalid page number: {start_s}")))?;
            let end: usize = end_s
                .trim()
                .parse()
                .map_err(|_| AuraError::invalid_input(format!("invalid page number: {end_s}")))?;
            if start == 0 || end == 0 || start > end || end > page_count {
                return Err(AuraError::invalid_input(format!(
                    "page range {part} is out of bounds (1..={page_count})"
                )));
            }
            for p in start..=end {
                pages.push(p - 1);
            }
        } else {
            let p: usize = part
                .parse()
                .map_err(|_| AuraError::invalid_input(format!("invalid page number: {part}")))?;
            if p == 0 || p > page_count {
                return Err(AuraError::invalid_input(format!(
                    "page {p} is out of bounds (1..={page_count})"
                )));
            }
            pages.push(p - 1);
        }
    }
    if pages.is_empty() {
        return Err(AuraError::invalid_input("specify at least one page (e.g. 1-3, 5)"));
    }
    Ok(pages)
}

#[derive(uniffi::Object)]
pub struct PdfDocument {
    bytes: Arc<Vec<u8>>,
    password: Option<String>,
    meta: DocumentMeta,
    renderers: Mutex<HashMap<ReadingTheme, PageRenderer>>,
}

#[uniffi::export]
impl PdfDocument {
    #[uniffi::constructor]
    pub fn open(bytes: Vec<u8>, password: Option<String>) -> Result<Arc<Self>, AuraError> {
        let arc_bytes = Arc::new(bytes);
        let info = inspect(arc_bytes.clone(), password.as_deref())?;
        let page_count = u32::try_from(info.pages.len()).map_err(|_| AuraError::InvalidPdf {
            msg: "page count overflow".into(),
        })?;
        let pages = info
            .pages
            .iter()
            .map(|p| PageDimension {
                width_pt: p.width,
                height_pt: p.height,
                rotation: p.rotation,
            })
            .collect();
        let meta = DocumentMeta {
            title: info.title,
            page_count,
            is_encrypted: info.encrypted,
            pages,
            outline: map_outline(&info.outline),
        };
        Ok(Arc::new(Self {
            bytes: arc_bytes,
            password,
            meta,
            renderers: Mutex::new(HashMap::new()),
        }))
    }

    pub fn metadata(&self) -> DocumentMeta {
        self.meta.clone()
    }

    pub fn render_page(&self, page: u32, scale: f32, theme: ReadingTheme, preview: bool) -> Result<RenderedBitmap, AuraError> {
        self.render_internal(page, scale, None, theme, preview)
    }

    pub fn render_tile(&self, page: u32, scale: f32, tile: TileRect, theme: ReadingTheme) -> Result<RenderedBitmap, AuraError> {
        self.render_internal(
            page,
            scale,
            Some(Tile {
                x: tile.x,
                y: tile.y,
                w: tile.width,
                h: tile.height,
            }),
            theme,
            false,
        )
    }

    pub fn extract_page_text(&self, page: u32) -> Result<String, AuraError> {
        let mut guard = self.renderers.lock().map_err(|_| AuraError::RenderError {
            msg: "renderer lock poisoned".into(),
        })?;
        let renderer = guard.entry(ReadingTheme::Light).or_insert_with(|| {
            let mut config = RenderConfig::default();
            config.password = self.password.as_deref().map(Arc::from);
            config.reading_colors = ReadingTheme::Light.into_reading_colors();
            PageRenderer::new(self.bytes.clone(), config)
        });
        let req = RenderRequest {
            page: page as usize,
            kind: RequestKind::Text,
            tile: None,
            scale: 1.0,
            tag: 0,
            preview: false,
        };
        let rendered = renderer.render(req);
        if let Some(err) = rendered.error {
            return Err(AuraError::RenderError { msg: err });
        }
        let Some(text) = rendered.text else {
            return Ok(String::new());
        };
        let mut out = String::new();
        for (i, g) in text.glyphs.iter().enumerate() {
            if i > 0 {
                if text.line_of.get(i) != text.line_of.get(i - 1) {
                    out.push('\n');
                } else if text.space_before.get(i).copied().unwrap_or(false) {
                    out.push(' ');
                }
            }
            out.push_str(&g.text);
        }
        Ok(out)
    }

    pub fn save_encrypted(&self, encryption: EncryptionOptions) -> Result<Vec<u8>, AuraError> {
        let mut doc = Document::open_with_password(self.bytes.clone(), self.password.as_deref())?;
        apply_encryption_and_save(&mut doc, Some(encryption))
    }
}

impl PdfDocument {
    fn render_internal(
        &self,
        page: u32,
        scale: f32,
        tile: Option<Tile>,
        theme: ReadingTheme,
        preview: bool,
    ) -> Result<RenderedBitmap, AuraError> {
        let page_idx = page as usize;
        if page_idx >= self.meta.pages.len() {
            return Err(AuraError::InvalidInput {
                msg: format!("page {} out of range", page + 1),
            });
        }
        let safe_scale = if scale.is_finite() && scale > 0.05 {
            scale.min(8.0)
        } else {
            1.0
        };
        let mut guard = self.renderers.lock().map_err(|_| AuraError::RenderError {
            msg: "renderer lock poisoned".into(),
        })?;
        let renderer = guard.entry(theme).or_insert_with(|| {
            let mut config = RenderConfig::default();
            config.password = self.password.as_deref().map(Arc::from);
            config.reading_colors = theme.into_reading_colors();
            PageRenderer::new(self.bytes.clone(), config)
        });
        let req = RenderRequest {
            page: page_idx,
            kind: RequestKind::Pixels,
            tile,
            scale: safe_scale,
            tag: 1,
            preview,
        };
        let rendered = renderer.render(req);
        if let Some(err) = rendered.error {
            return Err(AuraError::RenderError { msg: err });
        }
        Ok(RenderedBitmap {
            width: rendered.width,
            height: rendered.height,
            rgba_bytes: rendered.rgba.to_vec(),
        })
    }
}

#[uniffi::export]
pub fn create_pdf_from_images(images: Vec<ImageInput>, encryption: Option<EncryptionOptions>) -> Result<Vec<u8>, AuraError> {
    let pairs: Vec<(String, Vec<u8>)> = images.into_iter().map(|i| (i.name, i.bytes)).collect();
    let mut doc = from_images_with_resolution(&pairs, ImageResolution::Embedded)?;
    apply_encryption_and_save(&mut doc, encryption)
}

#[uniffi::export]
pub fn merge_pdfs(
    inputs: Vec<Vec<u8>>,
    passwords: Vec<Option<String>>,
    encryption: Option<EncryptionOptions>,
) -> Result<Vec<u8>, AuraError> {
    if inputs.is_empty() {
        return Err(AuraError::invalid_input("select at least one PDF to merge"));
    }
    let mut docs = Vec::with_capacity(inputs.len());
    for (idx, bytes) in inputs.into_iter().enumerate() {
        let pw = passwords.get(idx).and_then(|p| p.as_deref());
        let doc = Document::open_with_password(Arc::new(bytes), pw)?;
        docs.push((format!("Document {}", idx + 1), doc));
    }
    let refs: Vec<(&str, &Document)> = docs.iter().map(|(t, d)| (t.as_str(), d)).collect();
    let mut merged = combine(&refs)?;
    apply_encryption_and_save(&mut merged, encryption)
}

#[uniffi::export]
pub fn split_pdf_by_ranges(
    bytes: Vec<u8>,
    password: Option<String>,
    ranges_spec: String,
    encryption: Option<EncryptionOptions>,
) -> Result<Vec<u8>, AuraError> {
    let doc = Document::open_with_password(Arc::new(bytes), password.as_deref())?;
    let total = pdfcraft_organize::page_count(&doc)?;
    let selected = parse_page_ranges(&ranges_spec, total)?;
    let mut extracted = extract_pages(&doc, &selected)?;
    apply_encryption_and_save(&mut extracted, encryption)
}

#[uniffi::export]
pub fn create_pdf_from_note(
    title: String,
    body: String,
    page_size: PageSizePreset,
    font_size: f32,
    extra_font_bytes: Option<Vec<u8>>,
    encryption: Option<EncryptionOptions>,
) -> Result<Vec<u8>, AuraError> {
    let mut doc = note::build_note_pdf(&title, &body, page_size, font_size, extra_font_bytes.as_deref())?;
    apply_encryption_and_save(&mut doc, encryption)
}

#[uniffi::export]
pub fn atomic_write_file(path: String, bytes: Vec<u8>) -> Result<(), AuraError> {
    use std::io::Write as _;
    use std::sync::atomic::{AtomicU64, Ordering};

    static COUNTER: AtomicU64 = AtomicU64::new(0);

    let target = Path::new(&path);
    if target.is_dir() {
        return Err(AuraError::IoError {
            msg: format!("{}: is a directory", target.display()),
        });
    }
    let dir = target.parent().filter(|p| !p.as_os_str().is_empty()).unwrap_or(Path::new("."));
    let file_name = target
        .file_name()
        .and_then(|n| n.to_str())
        .ok_or_else(|| AuraError::IoError {
            msg: format!("{}: invalid target file name", target.display()),
        })?;
    std::fs::create_dir_all(dir).map_err(|e| AuraError::IoError { msg: e.to_string() })?;

    let seq = COUNTER.fetch_add(1, Ordering::Relaxed);
    let tmp_path = dir.join(format!(".{file_name}.{}.{seq}.tmp", std::process::id()));
    let write_res = (|| -> std::io::Result<()> {
        let mut f = std::fs::OpenOptions::new().write(true).create_new(true).open(&tmp_path)?;
        f.write_all(&bytes)?;
        f.sync_all()?;
        drop(f);
        std::fs::rename(&tmp_path, target)?;
        Ok(())
    })();
    if let Err(e) = write_res {
        let _ = std::fs::remove_file(&tmp_path);
        return Err(AuraError::IoError { msg: e.to_string() });
    }
    Ok(())
}

