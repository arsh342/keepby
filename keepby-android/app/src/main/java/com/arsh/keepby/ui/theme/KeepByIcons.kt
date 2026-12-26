package com.arsh.keepby.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Rounded 24dp Compose ImageVectors zero external icon-font binary dependency.
 * Unselected nav icons use stroked outlines; selected nav icons use filled paths.
 */
object KeepByIcons {
    private fun outlined(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        ).build()

    private fun filled(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = SolidColor(Color.Black),
            pathBuilder = block,
        ).build()

    val Inbox: ImageVector by lazy {
        outlined("Inbox") {
            moveTo(5f, 4f); lineTo(19f, 4f); lineTo(21f, 13f); lineTo(21f, 19f)
            lineTo(3f, 19f); lineTo(3f, 13f); close()
            moveTo(3f, 13f); lineTo(8f, 13f); lineTo(9.5f, 16f); lineTo(14.5f, 16f)
            lineTo(16f, 13f); lineTo(21f, 13f)
        }
    }

    val InboxFilled: ImageVector by lazy {
        filled("InboxFilled") {
            moveTo(5f, 3f); lineTo(19f, 3f); lineTo(22f, 13f); lineTo(22f, 19f)
            curveTo(22f, 20.1f, 21.1f, 21f, 20f, 21f); lineTo(4f, 21f)
            curveTo(2.9f, 21f, 2f, 20.1f, 2f, 19f); lineTo(2f, 13f); close()
            moveTo(5.8f, 5f); lineTo(4.2f, 12f); lineTo(8.5f, 12f); lineTo(10f, 15f)
            lineTo(14f, 15f); lineTo(15.5f, 12f); lineTo(19.8f, 12f); lineTo(18.2f, 5f); close()
        }
    }

    val SwipeQueue: ImageVector by lazy {
        outlined("SwipeQueue") {
            moveTo(6f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(6f, 19f); close()
            moveTo(9f, 9f); lineTo(15f, 9f)
            moveTo(9f, 13f); lineTo(13f, 13f)
            moveTo(3f, 8f); lineTo(3f, 16f)
            moveTo(21f, 8f); lineTo(21f, 16f)
        }
    }

    val SwipeQueueFilled: ImageVector by lazy {
        filled("SwipeQueueFilled") {
            moveTo(6f, 3f); lineTo(18f, 3f); curveTo(19.1f, 3f, 20f, 3.9f, 20f, 5f)
            lineTo(20f, 19f); curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
            lineTo(6f, 21f); curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
            lineTo(4f, 5f); curveTo(4f, 3.9f, 4.9f, 3f, 6f, 3f); close()
            moveTo(8f, 8f); lineTo(16f, 8f); lineTo(16f, 10f); lineTo(8f, 10f); close()
            moveTo(8f, 12f); lineTo(14f, 12f); lineTo(14f, 14f); lineTo(8f, 14f); close()
        }
    }

    val ShieldWarranty: ImageVector by lazy {
        outlined("ShieldWarranty") {
            moveTo(12f, 3f); lineTo(20f, 6f); lineTo(20f, 11.5f)
            curveTo(20f, 16.5f, 16.5f, 19.8f, 12f, 21f)
            curveTo(7.5f, 19.8f, 4f, 16.5f, 4f, 11.5f)
            lineTo(4f, 6f); close()
            moveTo(8.5f, 12f); lineTo(11f, 14.5f); lineTo(15.5f, 9.5f)
        }
    }

    val ShieldWarrantyFilled: ImageVector by lazy {
        filled("ShieldWarrantyFilled") {
            moveTo(12f, 2f); lineTo(20.5f, 5.5f); lineTo(20.5f, 11.5f)
            curveTo(20.5f, 16.9f, 16.9f, 20.6f, 12f, 22f)
            curveTo(7.1f, 20.6f, 3.5f, 16.9f, 3.5f, 11.5f)
            lineTo(3.5f, 5.5f); close()
        }
    }

    val DocumentScan: ImageVector by lazy {
        outlined("DocumentScan") {
            moveTo(4f, 8f); lineTo(4f, 4f); lineTo(8f, 4f)
            moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f)
            moveTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f)
            moveTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f)
            moveTo(6f, 12f); lineTo(18f, 12f)
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        outlined("PhotoLibrary") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 15f); lineTo(9f, 10f); lineTo(14f, 15f); lineTo(16.5f, 12.5f); lineTo(20f, 16f)
            moveTo(8.5f, 8.5f); lineTo(8.55f, 8.5f)
        }
    }

    val PdfFile: ImageVector by lazy {
        outlined("PdfFile") {
            moveTo(6f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 21f); lineTo(6f, 21f); close()
            moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
            moveTo(9f, 13f); lineTo(15f, 13f)
            moveTo(9f, 17f); lineTo(13f, 17f)
        }
    }

    val Calendar: ImageVector by lazy {
        outlined("Calendar") {
            moveTo(5f, 5f); lineTo(19f, 5f); quadTo(21f, 5f, 21f, 7f)
            lineTo(21f, 19f); quadTo(21f, 21f, 19f, 21f)
            lineTo(5f, 21f); quadTo(3f, 21f, 3f, 19f)
            lineTo(3f, 7f); quadTo(3f, 5f, 5f, 5f); close()
            moveTo(8f, 3f); lineTo(8f, 7f)
            moveTo(16f, 3f); lineTo(16f, 7f)
            moveTo(3f, 10f); lineTo(21f, 10f)
            moveTo(8f, 15f); lineTo(8.1f, 15f)
            moveTo(12f, 15f); lineTo(12.1f, 15f)
            moveTo(16f, 15f); lineTo(16.1f, 15f)
        }
    }

    val CalendarAdd: ImageVector by lazy {
        outlined("CalendarAdd") {
            moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 20f); lineTo(4f, 20f); close()
            moveTo(8f, 3f); lineTo(8f, 6f)
            moveTo(16f, 3f); lineTo(16f, 6f)
            moveTo(4f, 10f); lineTo(20f, 10f)
            moveTo(12f, 12.5f); lineTo(12f, 17.5f)
            moveTo(9.5f, 15f); lineTo(14.5f, 15f)
        }
    }

    val CopyCode: ImageVector by lazy {
        outlined("CopyCode") {
            moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 20f); lineTo(9f, 20f); close()
            moveTo(15f, 9f); lineTo(15f, 4f); lineTo(5f, 4f); lineTo(5f, 15f); lineTo(9f, 15f)
        }
    }

    val OpenInNew: ImageVector by lazy {
        outlined("OpenInNew") {
            moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f)
            moveTo(20f, 4f); lineTo(10f, 14f)
            moveTo(18f, 13f); lineTo(18f, 20f); lineTo(4f, 20f); lineTo(4f, 6f); lineTo(11f, 6f)
        }
    }

    val DeleteSweep: ImageVector by lazy {
        outlined("DeleteSweep") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
            moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
            moveTo(10f, 11f); lineTo(10f, 16f)
            moveTo(14f, 11f); lineTo(14f, 16f)
        }
    }

    val Snooze: ImageVector by lazy {
        outlined("Snooze") {
            moveTo(12f, 4f)
            curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
            curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
            curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
            curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f); close()
            moveTo(12f, 8f); lineTo(12f, 12f); lineTo(15f, 14f)
        }
    }

    val ExportPdf: ImageVector by lazy {
        outlined("ExportPdf") {
            moveTo(12f, 16f); lineTo(12f, 4f)
            moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
            moveTo(4f, 15f); lineTo(4f, 20f); lineTo(20f, 20f); lineTo(20f, 15f)
        }
    }

    val Settings: ImageVector by lazy {
        outlined("Settings") {
            moveTo(12f, 8.5f)
            curveTo(13.9f, 8.5f, 15.5f, 10.1f, 15.5f, 12f)
            curveTo(15.5f, 13.9f, 13.9f, 15.5f, 12f, 15.5f)
            curveTo(10.1f, 15.5f, 8.5f, 13.9f, 8.5f, 12f)
            curveTo(8.5f, 10.1f, 10.1f, 8.5f, 12f, 8.5f); close()
            moveTo(12f, 3f); lineTo(12f, 5.5f)
            moveTo(12f, 18.5f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5.5f, 12f)
            moveTo(18.5f, 12f); lineTo(21f, 12f)
            moveTo(5.6f, 5.6f); lineTo(7.4f, 7.4f)
            moveTo(16.6f, 16.6f); lineTo(18.4f, 18.4f)
            moveTo(18.4f, 5.6f); lineTo(16.6f, 7.4f)
            moveTo(7.4f, 16.6f); lineTo(5.6f, 18.4f)
        }
    }

    val Search: ImageVector by lazy {
        outlined("Search") {
            moveTo(11f, 4f)
            curveTo(14.9f, 4f, 18f, 7.1f, 18f, 11f)
            curveTo(18f, 14.9f, 14.9f, 18f, 11f, 18f)
            curveTo(7.1f, 18f, 4f, 14.9f, 4f, 11f)
            curveTo(4f, 7.1f, 7.1f, 4f, 11f, 4f); close()
            moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
        }
    }

    val Close: ImageVector by lazy {
        outlined("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        outlined("ArrowBack") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val Add: ImageVector by lazy {
        outlined("Add") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Check: ImageVector by lazy {
        outlined("Check") {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
        }
    }

    val Warning: ImageVector by lazy {
        outlined("Warning") {
            moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
            moveTo(12f, 10f); lineTo(12f, 14f)
            moveTo(12f, 16.8f); lineTo(12.05f, 16.8f)
        }
    }

    val VideoAd: ImageVector by lazy {
        outlined("VideoAd") {
            moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(3f, 18f); close()
            moveTo(10f, 9.5f); lineTo(15.5f, 12f); lineTo(10f, 14.5f); close()
        }
    }

    val Refresh: ImageVector by lazy {
        outlined("Refresh") {
            moveTo(19f, 12f)
            curveTo(19f, 15.9f, 15.9f, 19f, 12f, 19f)
            curveTo(8.1f, 19f, 5f, 15.9f, 5f, 12f)
            curveTo(5f, 8.1f, 8.1f, 5f, 12f, 5f)
            curveTo(14.6f, 5f, 16.8f, 6.4f, 18f, 8.4f)
            moveTo(18f, 4f); lineTo(18f, 8.5f); lineTo(13.5f, 8.5f)
        }
    }

    val Ticket: ImageVector by lazy {
        outlined("Ticket") {
            moveTo(3f, 7f); lineTo(21f, 7f); lineTo(21f, 10.5f)
            curveTo(19.5f, 10.5f, 19.5f, 13.5f, 21f, 13.5f)
            lineTo(21f, 17f); lineTo(3f, 17f); lineTo(3f, 13.5f)
            curveTo(4.5f, 13.5f, 4.5f, 10.5f, 3f, 10.5f); close()
            moveTo(10f, 7f); lineTo(10f, 17f)
        }
    }

    val TagCode: ImageVector by lazy {
        outlined("TagCode") {
            moveTo(4f, 12f); lineTo(12f, 4f); lineTo(20f, 4f); lineTo(20f, 12f); lineTo(12f, 20f); close()
            moveTo(15.5f, 8.5f); lineTo(15.55f, 8.5f)
        }
    }
}
