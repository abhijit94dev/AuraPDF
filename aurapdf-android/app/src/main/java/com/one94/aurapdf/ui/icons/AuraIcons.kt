package com.one94.aurapdf.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AuraIcons {
    private fun strokeIcon(
        name: String,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = 2.0f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
    ).build()

    val Home: ImageVector by lazy {
        strokeIcon("Home") {
            moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
            moveTo(6f, 9f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9f)
            moveTo(10f, 20f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 20f)
        }
    }

    val ToolsGrid: ImageVector by lazy {
        strokeIcon("ToolsGrid") {
            moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
            moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
            moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
            moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val MoreVert: ImageVector by lazy {
        ImageVector.Builder(
            name = "MoreVert",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color.White), pathFillType = PathFillType.NonZero) {
            moveTo(12f, 5.5f); curveTo(12.83f, 5.5f, 13.5f, 6.17f, 13.5f, 7f)
            curveTo(13.5f, 7.83f, 12.83f, 8.5f, 12f, 8.5f)
            curveTo(11.17f, 8.5f, 10.5f, 7.83f, 10.5f, 7f)
            curveTo(10.5f, 6.17f, 11.17f, 5.5f, 12f, 5.5f); close()
            moveTo(12f, 10.5f); curveTo(12.83f, 10.5f, 13.5f, 11.17f, 13.5f, 12f)
            curveTo(13.5f, 12.83f, 12.83f, 13.5f, 12f, 13.5f)
            curveTo(11.17f, 13.5f, 10.5f, 12.83f, 10.5f, 12f)
            curveTo(10.5f, 11.17f, 11.17f, 10.5f, 12f, 10.5f); close()
            moveTo(12f, 15.5f); curveTo(12.83f, 15.5f, 13.5f, 16.17f, 13.5f, 17f)
            curveTo(13.5f, 17.83f, 12.83f, 18.5f, 12f, 18.5f)
            curveTo(11.17f, 18.5f, 10.5f, 17.83f, 10.5f, 17f)
            curveTo(10.5f, 16.17f, 11.17f, 15.5f, 12f, 15.5f); close()
        }.build()
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(12f, 8.5f); curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
            curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
            curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
            curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
            moveTo(12f, 2.5f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21.5f)
            moveTo(4.2f, 7.5f); lineTo(6.4f, 8.8f)
            moveTo(17.6f, 15.2f); lineTo(19.8f, 16.5f)
            moveTo(4.2f, 16.5f); lineTo(6.4f, 15.2f)
            moveTo(17.6f, 8.8f); lineTo(19.8f, 7.5f)
        }
    }

    val PdfDoc: ImageVector by lazy {
        strokeIcon("PdfDoc") {
            moveTo(6f, 3f); lineTo(14f, 3f); lineTo(18f, 7f); lineTo(18f, 21f); lineTo(6f, 21f); close()
            moveTo(14f, 3f); lineTo(14f, 7f); lineTo(18f, 7f)
            moveTo(9f, 12f); lineTo(15f, 12f)
            moveTo(9f, 16f); lineTo(13f, 16f)
        }
    }

    val FolderOpen: ImageVector by lazy {
        strokeIcon("FolderOpen") {
            moveTo(3f, 6.5f); lineTo(9f, 6.5f); lineTo(11f, 9f); lineTo(20.5f, 9f); lineTo(20.5f, 19f); lineTo(3f, 19f); close()
        }
    }

    val ShieldOffline: ImageVector by lazy {
        strokeIcon("ShieldOffline") {
            moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
            curveTo(19f, 16f, 15.8f, 19.6f, 12f, 21f)
            curveTo(8.2f, 19.6f, 5f, 16f, 5f, 11.5f)
            lineTo(5f, 6f); close()
            moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.5f, 9.8f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            moveTo(6f, 11f); lineTo(18f, 11f); lineTo(18f, 20f); lineTo(6f, 20f); close()
            moveTo(8.5f, 11f); lineTo(8.5f, 7.5f)
            curveTo(8.5f, 5.5f, 10f, 4f, 12f, 4f)
            curveTo(14f, 4f, 15.5f, 5.5f, 15.5f, 7.5f)
            lineTo(15.5f, 11f)
        }
    }

    val Images: ImageVector by lazy {
        strokeIcon("Images") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 16f); lineTo(9f, 11f); lineTo(14f, 15.5f); lineTo(16.5f, 13f); lineTo(20f, 16.5f)
            moveTo(15f, 9f); lineTo(15.1f, 9f)
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("Camera") {
            moveTo(4f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f); lineTo(16.5f, 8f); lineTo(20f, 8f)
            lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(12f, 10.5f); curveTo(13.9f, 10.5f, 15.5f, 12.1f, 15.5f, 14f)
            curveTo(15.5f, 15.9f, 13.9f, 17.5f, 12f, 17.5f)
            curveTo(10.1f, 17.5f, 8.5f, 15.9f, 8.5f, 14f)
            curveTo(8.5f, 12.1f, 10.1f, 10.5f, 12f, 10.5f)
        }
    }

    val Merge: ImageVector by lazy {
        strokeIcon("Merge") {
            moveTo(7f, 4f); lineTo(7f, 10f); lineTo(12f, 14f); lineTo(12f, 20f)
            moveTo(17f, 4f); lineTo(17f, 10f); lineTo(12f, 14f)
            moveTo(9f, 17f); lineTo(12f, 20f); lineTo(15f, 17f)
        }
    }

    val Split: ImageVector by lazy {
        strokeIcon("Split") {
            moveTo(12f, 20f); lineTo(12f, 13f); lineTo(7f, 8f); lineTo(7f, 4f)
            moveTo(12f, 13f); lineTo(17f, 8f); lineTo(17f, 4f)
            moveTo(4.5f, 6.5f); lineTo(7f, 4f); lineTo(9.5f, 6.5f)
            moveTo(14.5f, 6.5f); lineTo(17f, 4f); lineTo(19.5f, 6.5f)
        }
    }

    val Note: ImageVector by lazy {
        strokeIcon("Note") {
            moveTo(5f, 4f); lineTo(19f, 4f); lineTo(19f, 20f); lineTo(5f, 20f); close()
            moveTo(8.5f, 9f); lineTo(15.5f, 9f)
            moveTo(8.5f, 13f); lineTo(15.5f, 13f)
            moveTo(8.5f, 17f); lineTo(13f, 17f)
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val BookmarkOutline: ImageVector by lazy {
        strokeIcon("BookmarkOutline") {
            moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20f); lineTo(12f, 15.5f); lineTo(6f, 20f); close()
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "BookmarkFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20f); lineTo(12f, 15.5f); lineTo(6f, 20f); close()
        }.build()
    }

    val ThemePalette: ImageVector by lazy {
        strokeIcon("ThemePalette") {
            moveTo(12f, 3.5f); curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
            curveTo(20.5f, 13.7f, 19.2f, 15f, 17.5f, 15f)
            lineTo(15f, 15f); curveTo(13.9f, 15f, 13f, 15.9f, 13f, 17f)
            curveTo(13f, 18.9f, 11.4f, 20.5f, 9.5f, 20.5f)
            curveTo(6.1f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
            curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
        }
    }

    val BookSwipe: ImageVector by lazy {
        strokeIcon("BookSwipe") {
            moveTo(3f, 6f); lineTo(12f, 6f); lineTo(12f, 18f); lineTo(3f, 18f); close()
            moveTo(12f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(12f, 18f)
        }
    }

    val VerticalScroll: ImageVector by lazy {
        strokeIcon("VerticalScroll") {
            moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 10f); lineTo(6f, 10f); close()
            moveTo(6f, 14f); lineTo(18f, 14f); lineTo(18f, 21f); lineTo(6f, 21f); close()
        }
    }

    val OutlineList: ImageVector by lazy {
        strokeIcon("OutlineList") {
            moveTo(8f, 6f); lineTo(20f, 6f)
            moveTo(8f, 12f); lineTo(20f, 12f)
            moveTo(8f, 18f); lineTo(20f, 18f)
            moveTo(4f, 6f); lineTo(4.2f, 6f)
            moveTo(4f, 12f); lineTo(4.2f, 12f)
            moveTo(4f, 18f); lineTo(4.2f, 18f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 4f); lineTo(15f, 4f)
            moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            moveTo(10.5f, 4.5f); curveTo(13.8f, 4.5f, 16.5f, 7.2f, 16.5f, 10.5f)
            curveTo(16.5f, 13.8f, 13.8f, 16.5f, 10.5f, 16.5f)
            curveTo(7.2f, 16.5f, 4.5f, 13.8f, 4.5f, 10.5f)
            curveTo(4.5f, 7.2f, 7.2f, 4.5f, 10.5f, 4.5f)
            moveTo(15f, 15f); lineTo(20f, 20f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            moveTo(12f, 3.2f); curveTo(16.86f, 3.2f, 20.8f, 7.14f, 20.8f, 12f)
            curveTo(20.8f, 16.86f, 16.86f, 20.8f, 12f, 20.8f)
            curveTo(7.14f, 20.8f, 3.2f, 16.86f, 3.2f, 12f)
            curveTo(3.2f, 7.14f, 7.14f, 3.2f, 12f, 3.2f)
            moveTo(12f, 11f); lineTo(12f, 16f)
            moveTo(12f, 8f); lineTo(12.05f, 8f)
        }
    }

    val CodeDev: ImageVector by lazy {
        strokeIcon("CodeDev") {
            moveTo(8.5f, 7.5f); lineTo(4f, 12f); lineTo(8.5f, 16.5f)
            moveTo(15.5f, 7.5f); lineTo(20f, 12f); lineTo(15.5f, 16.5f)
            moveTo(13.5f, 5.5f); lineTo(10.5f, 18.5f)
        }
    }

    val Mail: ImageVector by lazy {
        strokeIcon("Mail") {
            moveTo(3.5f, 6f); lineTo(20.5f, 6f); lineTo(20.5f, 18f); lineTo(3.5f, 18f); close()
            moveTo(4f, 6.5f); lineTo(12f, 13f); lineTo(20f, 6.5f)
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f); lineTo(20f, 9f); lineTo(20f, 20f); lineTo(9f, 20f); close()
            moveTo(5f, 15f); lineTo(4f, 15f); lineTo(4f, 4f); lineTo(15f, 4f); lineTo(15f, 5f)
        }
    }
}
