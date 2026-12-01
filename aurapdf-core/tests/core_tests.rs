use std::sync::Arc;

use aurapdf_core::{
    AuraError, EncryptionOptions, ImageInput, PageSizePreset, PdfDocument, ReadingTheme, TileRect, atomic_write_file,
    create_pdf_from_images, create_pdf_from_note, merge_pdfs, split_pdf_by_ranges,
};
use pdfcraft_render::inspect;

fn minimal_1x1_png() -> Vec<u8> {
    vec![
        0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x08, 0x02, 0x00, 0x00, 0x00, 0x90, 0x77, 0x53,
        0xDE, 0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41, 0x54, 0x08, 0xD7, 0x63, 0xF8, 0xCF, 0xC0, 0x00,
        0x00, 0x03, 0x01, 0x01, 0x00, 0x18, 0xDD, 0x8D, 0xB0, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E,
        0x44, 0xAE, 0x42, 0x60, 0x82,
    ]
}

#[test]
fn bengali_and_english_note_renders_and_extracts_across_themes() {
    let pdf_bytes = create_pdf_from_note(
        "AuraPDF নোট".into(),
        "আমার সোনার বাংলা, আমি তোমায় ভালোবাসি।\nHello AuraPDF 123!".into(),
        PageSizePreset::A4,
        14.0,
        None,
        None,
    )
    .expect("create Bengali+English note");

    let info = inspect(Arc::new(pdf_bytes.clone()), None).expect("inspect");
    assert_eq!(info.producer.as_deref(), Some("AuraPDF"));

    let doc = PdfDocument::open(pdf_bytes, None).expect("open");
    assert_eq!(doc.metadata().page_count, 1);

    let light = doc.render_page(0, 1.0, ReadingTheme::Light, false).expect("light");
    let sepia = doc.render_page(0, 1.0, ReadingTheme::WarmSepia, false).expect("sepia");
    let dark = doc.render_page(0, 1.0, ReadingTheme::PureDark, false).expect("dark");

    assert!(light.width > 500 && light.height > 800);
    assert_eq!(light.rgba_bytes.len(), (light.width * light.height * 4) as usize);
    assert_eq!(&light.rgba_bytes[0..4], &[0xFF, 0xFF, 0xFF, 0xFF]);
    assert_eq!(&sepia.rgba_bytes[0..4], &[0xF4, 0xEC, 0xD8, 0xFF]);
    assert_eq!(&dark.rgba_bytes[0..4], &[0x00, 0x00, 0x00, 0xFF]);

    let tile = doc
        .render_tile(
            0,
            1.5,
            TileRect {
                x: 0,
                y: 0,
                width: 256,
                height: 256,
            },
            ReadingTheme::Light,
        )
        .expect("tile");
    assert_eq!(tile.width, 256);
    assert_eq!(tile.height, 256);

    let extracted = doc.extract_page_text(0).expect("extract text");
    assert!(extracted.contains("AuraPDF"), "extracted={extracted}");
    assert!(extracted.contains("বাংলা"), "extracted={extracted}");
}

#[test]
fn images_merge_split_and_aes256_encryption_round_trip() {
    let img1 = create_pdf_from_images(
        vec![ImageInput {
            name: "one.png".into(),
            bytes: minimal_1x1_png(),
        }],
        None,
    )
    .expect("img1");
    let img2 = create_pdf_from_images(
        vec![ImageInput {
            name: "two.png".into(),
            bytes: minimal_1x1_png(),
        }],
        None,
    )
    .expect("img2");

    let merged = merge_pdfs(
        vec![img1, img2],
        vec![None, None],
        Some(EncryptionOptions {
            user_password: Some("secret123".into()),
            owner_password: None,
        }),
    )
    .expect("merge+encrypt");

    assert!(matches!(PdfDocument::open(merged.clone(), None), Err(AuraError::NeedsPassword)));
    assert!(matches!(
        PdfDocument::open(merged.clone(), Some("wrong".into())),
        Err(AuraError::WrongPassword)
    ));

    let opened = PdfDocument::open(merged.clone(), Some("secret123".into())).expect("open with pw");
    assert_eq!(opened.metadata().page_count, 2);
    assert!(opened.metadata().is_encrypted);

    let split = split_pdf_by_ranges(merged, Some("secret123".into()), "2".into(), None).expect("split");
    let split_doc = PdfDocument::open(split, None).expect("open split");
    assert_eq!(split_doc.metadata().page_count, 1);
}

#[test]
fn atomic_write_creates_exact_file() {
    let mut path = std::env::temp_dir();
    path.push("aurapdf_atomic_test.pdf");
    let _ = std::fs::remove_file(&path);
    atomic_write_file(path.to_string_lossy().into_owned(), b"%PDF-1.7\n".to_vec()).expect("atomic write");
    let read_back = std::fs::read(&path).expect("read back");
    assert_eq!(read_back, b"%PDF-1.7\n");
    let _ = std::fs::remove_file(&path);
}
