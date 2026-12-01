use std::collections::HashMap;
use std::sync::OnceLock;

use harfrust::{BufferClusterLevel, Direction, ShapeOptions, ShaperData, UnicodeBuffer, script};
use pdfcraft_cos::{Dict, Document, Object, PdfString, Stream};
use pdfcraft_fonts::INTER_REGULAR;
use pdfcraft_fonts::embedding::{embed_mapping, validate};
use skrifa::{FontRef, GlyphId, MetadataProvider};

use crate::{AuraError, PageSizePreset};

const BENGALI_FONT_BYTES: &[u8] = include_bytes!("../assets/fonts/NotoSansBengali-Regular.ttf");

/// A font face paired with its harfrust shaping data.
struct LoadedFace {
    bytes: Vec<u8>,
    upem: f64,
}

fn bengali_face() -> &'static LoadedFace {
    static FACE: OnceLock<LoadedFace> = OnceLock::new();
    FACE.get_or_init(|| {
        let upem = FontRef::new(BENGALI_FONT_BYTES)
            .map(|f| f.metrics(skrifa::instance::Size::unscaled(), skrifa::instance::LocationRef::default()).units_per_em.max(1) as f64)
            .unwrap_or(1000.0);
        LoadedFace {
            bytes: BENGALI_FONT_BYTES.to_vec(),
            upem,
        }
    })
}

fn latin_face() -> &'static LoadedFace {
    static FACE: OnceLock<LoadedFace> = OnceLock::new();
    FACE.get_or_init(|| {
        let upem = FontRef::new(INTER_REGULAR)
            .map(|f| f.metrics(skrifa::instance::Size::unscaled(), skrifa::instance::LocationRef::default()).units_per_em.max(1) as f64)
            .unwrap_or(1000.0);
        LoadedFace {
            bytes: INTER_REGULAR.to_vec(),
            upem,
        }
    })
}

#[derive(Clone, Copy, PartialEq, Eq, Hash)]
enum FontSlot {
    Latin,
    Bengali,
    Extra,
}

#[derive(Clone)]
struct ShapedGlyphDraw {
    font: FontSlot,
    gid: GlyphId,
    cluster_id: usize,
    cluster_text: String,
    x_offset: f64,
    y_offset: f64,
    x_advance: f64,
    pdf_advance: f64,
}

fn is_bengali_char(c: char) -> bool {
    matches!(c as u32, 0x0980..=0x09FF)
}

fn is_joiner_or_mark(c: char) -> bool {
    matches!(c, '\u{200C}' | '\u{200D}')
}

fn face_covers_char(bytes: &[u8], c: char) -> bool {
    FontRef::new(bytes)
        .ok()
        .and_then(|f| f.charmap().map(c))
        .is_some_and(|g| g.to_u32() != 0)
}

fn select_font_for_char(c: char, extra: Option<&[u8]>) -> FontSlot {
    if is_bengali_char(c) {
        return FontSlot::Bengali;
    }
    if face_covers_char(INTER_REGULAR, c) {
        return FontSlot::Latin;
    }
    if extra.is_some_and(|b| face_covers_char(b, c)) {
        return FontSlot::Extra;
    }
    if face_covers_char(BENGALI_FONT_BYTES, c) {
        return FontSlot::Bengali;
    }
    FontSlot::Latin
}

fn split_script_runs(line: &str, extra: Option<&[u8]>) -> Vec<(FontSlot, String)> {
    let mut runs: Vec<(FontSlot, String)> = Vec::new();
    let mut active_slot: Option<FontSlot> = None;

    for ch in line.chars() {
        let slot = if is_joiner_or_mark(ch) {
            active_slot.unwrap_or(FontSlot::Bengali)
        } else if ch == ' ' {
            // Keep spaces in the active run so Bengali word-spacing stays smooth.
            active_slot.unwrap_or(FontSlot::Latin)
        } else {
            select_font_for_char(ch, extra)
        };
        active_slot = Some(slot);
        match runs.last_mut() {
            Some((last_slot, buf)) if *last_slot == slot => buf.push(ch),
            _ => runs.push((slot, ch.to_string())),
        }
    }
    runs
}

fn detect_harfrust_script(slot: FontSlot, text: &str) -> harfrust::Script {
    match slot {
        FontSlot::Bengali => script::BENGALI,
        FontSlot::Extra => {
            if text.chars().any(is_bengali_char) {
                script::BENGALI
            } else {
                script::LATIN
            }
        }
        FontSlot::Latin => {
            for c in text.chars() {
                match u32::from(c) {
                    0x0370..=0x03FF | 0x1F00..=0x1FFF => return script::GREEK,
                    0x0400..=0x052F | 0x1C80..=0x1C8F | 0x2DE0..=0x2DFF | 0xA640..=0xA69F => return script::CYRILLIC,
                    _ => {}
                }
            }
            script::LATIN
        }
    }
}

fn shape_run(
    text: &str,
    slot: FontSlot,
    font_bytes: &[u8],
    upem: f64,
    font_size: f64,
) -> Result<Vec<ShapedGlyphDraw>, AuraError> {
    if text.is_empty() {
        return Ok(Vec::new());
    }
    let font = FontRef::new(font_bytes).map_err(|e| AuraError::invalid_input(format!("invalid font: {e}")))?;
    let data = ShaperData::new(&font);
    let shaper = data.shaper(&font).build();

    let mut buffer = UnicodeBuffer::new();
    buffer.push_str(text);
    buffer.set_direction(Direction::LeftToRight);
    buffer.set_script(detect_harfrust_script(slot, text));
    buffer.set_cluster_level(BufferClusterLevel::MonotoneGraphemes);

    let shaped = shaper.shape(buffer, ShapeOptions::new());
    let infos = shaped.glyph_infos();
    let positions = shaped.glyph_positions();

    let mut starts: Vec<usize> = infos.iter().map(|g| g.cluster as usize).collect();
    starts.sort_unstable();
    starts.dedup();

    let scale = font_size / upem.max(1.0);
    let advances = font.glyph_metrics(skrifa::instance::Size::unscaled(), skrifa::instance::LocationRef::default());
    let mut out = Vec::with_capacity(infos.len());

    for (info, pos) in infos.iter().zip(positions.iter()) {
        let start = info.cluster as usize;
        let end = starts.get(starts.partition_point(|s| *s <= start)).copied().unwrap_or(text.len());
        let cluster_text = text.get(start..end).unwrap_or_default().to_string();
        let gid = GlyphId::new(info.glyph_id);
        let pdf_advance = f64::from(advances.advance_width(gid).unwrap_or(0.0)) * scale;
        out.push(ShapedGlyphDraw {
            font: slot,
            gid,
            cluster_id: start,
            cluster_text,
            x_offset: f64::from(pos.x_offset) * scale,
            y_offset: f64::from(pos.y_offset) * scale,
            x_advance: f64::from(pos.x_advance) * scale,
            pdf_advance,
        });
    }
    Ok(out)
}

fn shape_line(
    line: &str,
    font_size: f64,
    extra: Option<&LoadedFace>,
) -> Result<(Vec<ShapedGlyphDraw>, f64), AuraError> {
    let extra_bytes = extra.map(|e| e.bytes.as_slice());
    let runs = split_script_runs(line, extra_bytes);
    let mut glyphs = Vec::new();
    let mut width = 0.0;
    let mut cluster_base = 0usize;

    for (slot, run_text) in runs {
        let (bytes, upem) = match slot {
            FontSlot::Bengali => {
                let f = bengali_face();
                (f.bytes.as_slice(), f.upem)
            }
            FontSlot::Latin => {
                let f = latin_face();
                (f.bytes.as_slice(), f.upem)
            }
            FontSlot::Extra => {
                let f = extra.ok_or_else(|| AuraError::invalid_input("missing custom font"))?;
                (f.bytes.as_slice(), f.upem)
            }
        };
        let shaped = shape_run(&run_text, slot, bytes, upem, font_size)?;
        for mut g in shaped {
            g.cluster_id += cluster_base;
            width += g.x_advance;
            glyphs.push(g);
        }
        cluster_base = cluster_base.saturating_add(run_text.len()).saturating_add(1);
    }
    Ok((glyphs, width))
}

fn split_grapheme_clusters(word: &str) -> Vec<&str> {
    let mut parts = Vec::new();
    let mut start = 0;
    for (idx, ch) in word.char_indices().skip(1) {
        // Keep Bengali vowel signs, virama/hasanta, and joiners attached to their base cluster.
        let keep_together = matches!(ch as u32, 0x0981..=0x0983 | 0x09BC | 0x09BE..=0x09CD | 0x09D7 | 0x09E2..=0x09E3)
            || is_joiner_or_mark(ch);
        if !keep_together {
            if let Some(s) = word.get(start..idx) {
                parts.push(s);
            }
            start = idx;
        }
    }
    if let Some(tail) = word.get(start..)
        && !tail.is_empty()
    {
        parts.push(tail);
    }
    parts
}

fn wrap_shaped_text(
    text: &str,
    font_size: f64,
    max_width: f64,
    extra: Option<&LoadedFace>,
) -> Result<Vec<(Vec<ShapedGlyphDraw>, f64)>, AuraError> {
    let mut lines = Vec::new();
    let normalized = text.replace("\r\n", "\n").replace('\t', "    ");
    for para in normalized.split(['\n', '\r']) {
        if para.is_empty() {
            lines.push((Vec::new(), 0.0));
            continue;
        }
        let mut current = String::new();
        for word in para.split(' ') {
            let candidate = if current.is_empty() {
                word.to_string()
            } else {
                format!("{current} {word}")
            };
            let (_, cand_w) = shape_line(&candidate, font_size, extra)?;
            if cand_w <= max_width {
                current = candidate;
                continue;
            }
            if !current.is_empty() {
                lines.push(shape_line(&current, font_size, extra)?);
                current.clear();
            }
            // Word itself exceeds max_width: split safely along cluster boundaries.
            let (_, word_w) = shape_line(word, font_size, extra)?;
            if word_w <= max_width {
                current = word.to_string();
            } else {
                for cluster in split_grapheme_clusters(word) {
                    let test = format!("{current}{cluster}");
                    let (_, test_w) = shape_line(&test, font_size, extra)?;
                    if !current.is_empty() && test_w > max_width {
                        lines.push(shape_line(&current, font_size, extra)?);
                        current = cluster.to_string();
                    } else {
                        current = test;
                    }
                }
            }
        }
        if !current.is_empty() {
            lines.push(shape_line(&current, font_size, extra)?);
        }
    }
    Ok(lines)
}

fn utf16be_hex(s: &str) -> String {
    let mut hex = String::from("FEFF");
    for unit in s.encode_utf16() {
        hex.push_str(&format!("{unit:04X}"));
    }
    hex
}

/// Build a Unicode-aware PDF document for Quick Note to PDF, supporting English, Bengali
/// (via bundled Noto Sans Bengali + HarfRust OpenType shaping), and optional user-supplied TTF.
pub fn build_note_pdf(
    title: &str,
    body: &str,
    page_size: PageSizePreset,
    font_size: f32,
    extra_font_bytes: Option<&[u8]>,
) -> Result<Document, AuraError> {
    let extra = if let Some(bytes) = extra_font_bytes {
        validate(bytes).map_err(AuraError::invalid_input)?;
        let upem = FontRef::new(bytes)
            .map_err(|e| AuraError::invalid_input(e.to_string()))?
            .metrics(skrifa::instance::Size::unscaled(), skrifa::instance::LocationRef::default())
            .units_per_em
            .max(1) as f64;
        Some(LoadedFace {
            bytes: bytes.to_vec(),
            upem,
        })
    } else {
        None
    };

    let size = if font_size.is_finite() && font_size > 0.0 {
        f64::from(font_size).clamp(6.0, 64.0)
    } else {
        12.0
    };
    let (page_w, page_h): (f64, f64) = match page_size {
        PageSizePreset::A4 => (595.28, 841.89),
        PageSizePreset::Letter => (612.0, 792.0),
    };
    let margin: f64 = 54.0;
    let content_w = (page_w - 2.0 * margin).max(72.0);
    let line_h = size * 1.45;

    let mut shaped_lines = Vec::new();
    let trimmed_title = title.trim();
    if !trimmed_title.is_empty() {
        let title_size = (size * 1.35).min(28.0);
        let title_lines = wrap_shaped_text(trimmed_title, title_size, content_w, extra.as_ref())?;
        for l in title_lines {
            shaped_lines.push((title_size, l.0));
        }
        shaped_lines.push((size * 0.6, Vec::new()));
    }
    let body_lines = wrap_shaped_text(body, size, content_w, extra.as_ref())?;
    for l in body_lines {
        shaped_lines.push((size, l.0));
    }
    if shaped_lines.is_empty() {
        shaped_lines.push((size, Vec::new()));
    }

    // Collect unique (FontSlot, GlyphId, cluster_text) mappings across the document so each font
    // is embedded once with exact CIDToGIDMap & ToUnicode.
    let mut mapping_lists: HashMap<FontSlot, Vec<(String, GlyphId)>> = HashMap::new();
    let mut mapping_index: HashMap<(FontSlot, u32, String), u16> = HashMap::new();

    for (_, glyphs) in &shaped_lines {
        for g in glyphs {
            if g.gid.to_u32() == 0 {
                continue;
            }
            let key = (g.font, g.gid.to_u32(), g.cluster_text.clone());
            if !mapping_index.contains_key(&key) {
                let list = mapping_lists.entry(g.font).or_default();
                let cid = u16::try_from(list.len().saturating_add(1))
                    .map_err(|_| AuraError::invalid_input("note exceeds 65534 unique shaped glyphs"))?;
                list.push((g.cluster_text.clone(), g.gid));
                mapping_index.insert(key, cid);
            }
        }
    }

    let mut doc = Document::new_empty();
    let tree_ref = doc
        .root()
        .and_then(|r| doc.get(r).as_dict().and_then(|d| d.reference(b"Pages")))
        .ok_or_else(|| AuraError::invalid_pdf("new document missing page tree"))?;

    let mut font_dict = Dict::new();
    let mut font_resource_names: HashMap<FontSlot, String> = HashMap::new();

    for (slot, mappings) in &mapping_lists {
        if mappings.is_empty() {
            continue;
        }
        let (bytes, family) = match slot {
            FontSlot::Latin => (latin_face().bytes.as_slice(), "Inter-Regular"),
            FontSlot::Bengali => (bengali_face().bytes.as_slice(), "NotoSansBengali-Regular"),
            FontSlot::Extra => (
                extra.as_ref().map(|e| e.bytes.as_slice()).unwrap_or_default(),
                "AuraCustomFont",
            ),
        };
        let res_name = embed_mapping(&mut doc, &mut font_dict, bytes, family, mappings)
            .map_err(AuraError::invalid_input)?;
        font_resource_names.insert(*slot, res_name);
    }

    let mut page_kids = Vec::new();
    let mut idx = 0usize;
    while idx < shaped_lines.len() {
        let mut y = page_h - margin - shaped_lines[idx].0;
        let mut stream_buf = String::from("BT\n");
        let mut active_font: Option<(String, f64)> = None;

        while idx < shaped_lines.len() {
            let (line_size, ref glyphs) = shaped_lines[idx];
            let step = if glyphs.is_empty() { line_size } else { line_size * 1.45 };
            if y < margin && idx > 0 {
                break;
            }
            stream_buf.push_str(&format!("1 0 0 1 {margin:.3} {y:.3} Tm\n"));
            let mut cursor_x = margin;
            let mut cursor_y = y;
            let mut pen_x = margin;
            let mut hex_run = String::new();

            let flush_hex = |buf: &mut String, hex: &mut String| {
                if !hex.is_empty() {
                    buf.push('<');
                    buf.push_str(hex);
                    buf.push_str("> Tj\n");
                    hex.clear();
                }
            };

            // Group contiguous glyphs of the same cluster so multi-glyph clusters (like Bengali
            // matras/ligatures) emit `/Span << /ActualText <FEFF...> >> BDC ... EMC`.
            let mut g_idx = 0usize;
            while g_idx < glyphs.len() {
                let cid_key = glyphs[g_idx].cluster_id;
                let mut g_end = g_idx + 1;
                while g_end < glyphs.len() && glyphs[g_end].cluster_id == cid_key {
                    g_end += 1;
                }
                let multi_glyph = g_end - g_idx > 1 && !glyphs[g_idx].cluster_text.is_empty();
                if multi_glyph {
                    flush_hex(&mut stream_buf, &mut hex_run);
                    let actual_hex = utf16be_hex(&glyphs[g_idx].cluster_text);
                    stream_buf.push_str(&format!("/Span << /ActualText <{actual_hex}> >> BDC\n"));
                }
                for g in &glyphs[g_idx..g_end] {
                    if g.gid.to_u32() != 0
                        && let Some(res_name) = font_resource_names.get(&g.font)
                        && let Some(&cid) = mapping_index.get(&(g.font, g.gid.to_u32(), g.cluster_text.clone()))
                    {
                        if active_font.as_ref().is_none_or(|(n, s)| n != res_name || (*s - line_size).abs() > 0.01) {
                            flush_hex(&mut stream_buf, &mut hex_run);
                            stream_buf.push_str(&format!("/{res_name} {line_size:.2} Tf\n"));
                            active_font = Some((res_name.clone(), line_size));
                        }
                        let target_x = pen_x + g.x_offset;
                        let target_y = y + g.y_offset;
                        let dx = target_x - cursor_x;
                        let dy = target_y - cursor_y;
                        if dx.abs() < 0.02 && dy.abs() < 0.02 {
                            hex_run.push_str(&format!("{cid:04X}"));
                            cursor_x += g.pdf_advance;
                        } else if dy.abs() < 0.02 {
                            flush_hex(&mut stream_buf, &mut hex_run);
                            let adjust = -(dx * 1000.0 / line_size.max(1.0));
                            stream_buf.push_str(&format!("[{adjust:.1} <{cid:04X}>] TJ\n"));
                            cursor_x += dx + g.pdf_advance;
                        } else {
                            flush_hex(&mut stream_buf, &mut hex_run);
                            stream_buf.push_str(&format!("{dx:.3} {dy:.3} Td <{cid:04X}> Tj\n"));
                            cursor_x += dx + g.pdf_advance;
                            cursor_y += dy;
                        }
                    }
                    pen_x += g.x_advance;
                }
                if multi_glyph {
                    flush_hex(&mut stream_buf, &mut hex_run);
                    stream_buf.push_str("EMC\n");
                }
                g_idx = g_end;
            }
            flush_hex(&mut stream_buf, &mut hex_run);
            y -= step.max(line_h * 0.5);
            idx += 1;
            if y < margin {
                break;
            }
        }
        stream_buf.push_str("ET\n");

        let mut resources = Dict::new();
        if !font_dict.is_empty() {
            resources.set(b"Font".to_vec(), Object::Dict(font_dict.clone()));
        }
        let content_ref = doc.add(Object::Stream(Stream::flate(Dict::new(), stream_buf.as_bytes())));
        let mut page = Dict::new();
        page.set(b"Type".to_vec(), Object::name("Page"));
        page.set(b"Parent".to_vec(), Object::Ref(tree_ref));
        page.set(
            b"MediaBox".to_vec(),
            Object::Array(vec![0.into(), 0.into(), Object::Real(page_w), Object::Real(page_h)]),
        );
        page.set(b"Resources".to_vec(), Object::Dict(resources));
        page.set(b"Contents".to_vec(), Object::Ref(content_ref));
        page_kids.push(Object::Ref(doc.add(page)));
    }

    let count = i64::try_from(page_kids.len()).map_err(|_| AuraError::invalid_input("too many pages"))?;
    doc.update_dict(tree_ref, |d| {
        d.set(b"Count".to_vec(), Object::Int(count));
        d.set(b"Kids".to_vec(), Object::Array(page_kids));
    })
    .map_err(|e| AuraError::invalid_pdf(e.to_string()))?;

    let mut info = Dict::new();
    if !trimmed_title.is_empty() {
        info.set(b"Title".to_vec(), PdfString::text(trimmed_title));
    }
    info.set(b"Producer".to_vec(), PdfString::text("AuraPDF"));
    let info_ref = doc.add(info);
    doc.trailer_mut().set(b"Info".to_vec(), Object::Ref(info_ref));

    Ok(doc)
}
