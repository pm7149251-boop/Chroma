package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lightweight bundled 24x24 vector icon set replacing both material-icons-core
 * and material-icons-extended to keep APK size minimal.
 */
object StudioIcons {
    val Add: ImageVector by lazy {
        strokeIcon("Add", "M12,5 L12,19 M5,12 L19,12")
    }

    val AddBox: ImageVector by lazy {
        fillAndStrokeIcon(
            name = "AddBox",
            fillPath = null,
            strokePath = "M5,3 L19,3 A2,2 0 0,1 21,5 L21,19 A2,2 0 0,1 19,21 L5,21 A2,2 0 0,1 3,19 L3,5 A2,2 0 0,1 5,3 Z M12,8 L12,16 M8,12 L16,12",
        )
    }

    val AddPhotoAlternate: ImageVector by lazy {
        strokeIcon(
            name = "AddPhotoAlternate",
            d = "M19,11 L19,19 A2,2 0 0,1 17,21 L5,21 A2,2 0 0,1 3,19 L3,7 A2,2 0 0,1 5,5 L13,5 " +
                "M19,2 L19,8 M16,5 L22,5 " +
                "M3,16 L8,11 L12,15 L15,12 L19,16",
        )
    }

    val Archive: ImageVector by lazy {
        strokeIcon(
            name = "Archive",
            d = "M3,4 L21,4 L21,8 L3,8 Z M5,8 L5,19 A2,2 0 0,0 7,21 L17,21 A2,2 0 0,0 19,19 L19,8 M10,12 L14,12",
        )
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon(
            name = "ArrowBack",
            d = "M19,12 L5,12 M12,19 L5,12 L12,5",
            autoMirror = true,
        )
    }

    val Brush: ImageVector by lazy {
        fillIcon(
            name = "Brush",
            d = "M7,14 C5.34,14 4,15.34 4,17 C4,18.31 2.84,19 2,19 C2.92,20.22 4.49,21 6,21 " +
                "C8.21,21 10,19.21 10,17 C10,15.34 8.66,14 7,14 Z " +
                "M20.71,4.63 L19.37,3.29 C18.98,2.9 18.35,2.9 17.96,3.29 L9,12.25 L11.75,15 " +
                "L20.71,6.04 C21.1,5.65 21.1,5.02 20.71,4.63 Z",
        )
    }

    val CenterFocusStrong: ImageVector by lazy {
        strokeIcon(
            name = "CenterFocusStrong",
            d = "M4,8 L4,5 A1,1 0 0,1 5,4 L8,4 " +
                "M16,4 L19,4 A1,1 0 0,1 20,5 L20,8 " +
                "M20,16 L20,19 A1,1 0 0,1 19,20 L16,20 " +
                "M8,20 L5,20 A1,1 0 0,1 4,19 L4,16 " +
                "M12,9 A3,3 0 1,0 12,15 A3,3 0 1,0 12,9 Z",
        )
    }

    val Check: ImageVector by lazy {
        strokeIcon(
            name = "Check",
            d = "M5,12.5 L10,17.5 L19,7.5",
            strokeWidth = 2.4f,
        )
    }

    val CheckCircle: ImageVector by lazy {
        strokeIcon(
            name = "CheckCircle",
            d = "M7.5,12.5 L10.5,15.5 L16.5,9",
            strokeWidth = 2.5f,
        )
    }

    val Close: ImageVector by lazy {
        strokeIcon(
            name = "Close",
            d = "M6,6 L18,18 M18,6 L6,18",
        )
    }

    val Colorize: ImageVector by lazy {
        fillIcon(
            name = "Colorize",
            d = "M20.71,5.63 L18.37,3.29 C17.98,2.9 17.35,2.9 16.96,3.29 L13.84,6.41 L12.63,5.2 " +
                "C12.24,4.81 11.61,4.81 11.22,5.2 C10.83,5.59 10.83,6.22 11.22,6.61 L11.92,7.31 " +
                "L3.29,15.94 C3.1,16.13 3,16.38 3,16.65 L3,20 C3,20.55 3.45,21 4,21 L7.35,21 " +
                "C7.62,21 7.87,20.9 8.06,20.71 L16.69,12.08 L17.39,12.78 C17.78,13.17 18.41,13.17 18.8,12.78 " +
                "C19.19,12.39 19.19,11.76 18.8,11.37 L17.59,10.16 L20.71,7.04 C21.1,6.65 21.1,6.02 20.71,5.63 Z " +
                "M6.92,19 L5,17.08 L13.06,9.02 L14.98,10.94 L6.92,19 Z",
        )
    }

    val ContentCopy: ImageVector by lazy {
        strokeIcon(
            name = "ContentCopy",
            d = "M9,9 L18,9 A2,2 0 0,1 20,11 L20,19 A2,2 0 0,1 18,21 L9,21 A2,2 0 0,1 7,19 L7,11 A2,2 0 0,1 9,9 Z " +
                "M15,5 L15,5 A2,2 0 0,0 13,3 L6,3 A2,2 0 0,0 4,5 L4,14 A2,2 0 0,0 5,15.7",
        )
    }

    val Delete: ImageVector by lazy {
        strokeIcon(
            name = "Delete",
            d = "M4,7 L20,7 M9,7 L9,4 L15,4 L15,7 " +
                "M6,7 L7,19 A2,2 0 0,0 9,21 L15,21 A2,2 0 0,0 17,19 L18,7 " +
                "M10,11 L10,17 M14,11 L14,17",
        )
    }

    val DeleteForever: ImageVector by lazy {
        strokeIcon(
            name = "DeleteForever",
            d = "M4,7 L20,7 M9,7 L9,4 L15,4 L15,7 " +
                "M6,7 L7,19 A2,2 0 0,0 9,21 L15,21 A2,2 0 0,0 17,19 L18,7 " +
                "M9.5,11.5 L14.5,16.5 M14.5,11.5 L9.5,16.5",
        )
    }

    val DeleteOutline: ImageVector by lazy {
        Delete
    }

    val Download: ImageVector by lazy {
        strokeIcon(
            name = "Download",
            d = "M12,4 L12,15 M7,10.5 L12,15.5 L17,10.5 M5,20 L19,20",
        )
    }

    val DragHandle: ImageVector by lazy {
        strokeIcon(
            name = "DragHandle",
            d = "M5,9.5 L19,9.5 M5,14.5 L19,14.5",
        )
    }

    val Edit: ImageVector by lazy {
        strokeIcon(
            name = "Edit",
            d = "M16.5,3.5 L20.5,7.5 L8,20 L4,20 L4,16 Z M13.5,6.5 L17.5,10.5",
        )
    }

    val Eraser: ImageVector by lazy {
        strokeIcon(
            name = "Eraser",
            d = "M16.24,3.56 L20.44,7.76 A1.5,1.5 0 0,1 20.44,9.88 L11.12,19.2 " +
                "A2,2 0 0,1 9.7,19.8 L5.4,19.8 A1.5,1.5 0 0,1 4.34,19.36 L2.64,17.66 " +
                "A1.5,1.5 0 0,1 2.64,15.54 L14.12,3.56 A1.5,1.5 0 0,1 16.24,3.56 Z " +
                "M8.5,9.2 L14.8,15.5 M10,19.8 L20,19.8",
        )
    }

    val GridOn: ImageVector by lazy {
        strokeIcon(
            name = "GridOn",
            d = "M4,4 L20,4 A1,1 0 0,1 21,5 L21,19 A1,1 0 0,1 20,20 L4,20 A1,1 0 0,1 3,19 L3,5 A1,1 0 0,1 4,4 Z " +
                "M9,4 L9,20 M15,4 L15,20 M3,9.5 L21,9.5 M3,14.5 L21,14.5",
        )
    }

    val Keyboard: ImageVector by lazy {
        strokeIcon(
            name = "Keyboard",
            d = "M4,6 L20,6 A2,2 0 0,1 22,8 L22,16 A2,2 0 0,1 20,18 L4,18 A2,2 0 0,1 2,16 L2,8 A2,2 0 0,1 4,6 Z " +
                "M6,10 L6.5,10 M10,10 L10.5,10 M14,10 L14.5,10 M18,10 L18.5,10 " +
                "M7,14 L17,14",
        )
    }

    val Layers: ImageVector by lazy {
        strokeIcon(
            name = "Layers",
            d = "M12,3 L21,8 L12,13 L3,8 Z M3,12.5 L12,17.5 L21,12.5 M3,16.5 L12,21.5 L21,16.5",
        )
    }

    val LayersClear: ImageVector by lazy {
        strokeIcon(
            name = "LayersClear",
            d = "M12,3 L20,7.5 L15.5,10 M9,11.5 L4,8.5 L8,6.2 " +
                "M4,13 L12,17.5 L17,14.7 M4,17 L12,21.5 L19.5,17.3 " +
                "M3.5,3.5 L20.5,20.5",
        )
    }

    val MergeType: ImageVector by lazy {
        strokeIcon(
            name = "MergeType",
            d = "M12,14 L12,4 M8,8 L12,4 L16,8 M7,20 L12,14 L17,20",
        )
    }

    val MoreVert: ImageVector by lazy {
        fillIcon(
            name = "MoreVert",
            d = "M12,8 A2,2 0 1,0 12,4 A2,2 0 1,0 12,8 Z " +
                "M12,14 A2,2 0 1,0 12,10 A2,2 0 1,0 12,14 Z " +
                "M12,20 A2,2 0 1,0 12,16 A2,2 0 1,0 12,20 Z",
        )
    }

    val NoteAdd: ImageVector by lazy {
        strokeIcon(
            name = "NoteAdd",
            d = "M6,3 L14,3 L19,8 L19,19 A2,2 0 0,1 17,21 L6,21 A2,2 0 0,1 4,19 L4,5 A2,2 0 0,1 6,3 Z " +
                "M14,3 L14,8 L19,8 M11.5,12 L11.5,17 M9,14.5 L14,14.5",
        )
    }

    val OpenWith: ImageVector by lazy {
        strokeIcon(
            name = "OpenWith",
            d = "M12,3 L12,21 M3,12 L21,12 " +
                "M9,6 L12,3 L15,6 M9,18 L12,21 L15,18 " +
                "M6,9 L3,12 L6,15 M18,9 L21,12 L18,15",
        )
    }

    val Palette: ImageVector by lazy {
        strokeIcon(
            name = "Palette",
            d = "M12,3 A9,9 0 0,0 3,12 A9,9 0 0,0 12,21 C13.66,21 15,19.66 15,18 " +
                "C15,17.24 14.71,16.55 14.23,16.02 C13.78,15.52 13.5,14.86 13.5,14.13 " +
                "C13.5,12.95 14.45,12 15.63,12 L17.5,12 A3.5,3.5 0 0,0 21,8.5 C21,5.46 16.97,3 12,3 Z " +
                "M7.5,11.5 L7.55,11.5 M10,7.8 L10.05,7.8 M14.5,7.8 L14.55,7.8 M7.8,15.5 L7.85,15.5",
        )
    }

    val PhotoLibrary: ImageVector by lazy {
        strokeIcon(
            name = "PhotoLibrary",
            d = "M8,3 L19,3 A2,2 0 0,1 21,5 L21,16 A2,2 0 0,1 19,18 L8,18 A2,2 0 0,1 6,16 L6,5 A2,2 0 0,1 8,3 Z " +
                "M3,7 L3,19 A2,2 0 0,0 5,21 L17,21 " +
                "M6,14 L10.5,9.5 L14,13 L16.5,10.5 L21,15",
        )
    }

    val PushPin: ImageVector by lazy {
        fillIcon(
            name = "PushPin",
            d = "M16,9 L16,4 L17,4 C17.55,4 18,3.55 18,3 C18,2.45 17.55,2 17,2 L7,2 " +
                "C6.45,2 6,2.45 6,3 C6,3.55 6.45,4 7,4 L8,4 L8,9 C8,10.66 6.66,12 5,12 L5,14 " +
                "L10.97,14 L10.97,21 L11.97,22 L12.97,21 L12.97,14 L19,14 L19,12 " +
                "C17.34,12 16,10.66 16,9 Z",
        )
    }

    val Redo: ImageVector by lazy {
        strokeIcon(
            name = "Redo",
            d = "M15,6 L20,11 L15,16 M20,11 L9,11 A5,5 0 0,0 9,21 L11,21",
            autoMirror = true,
        )
    }

    val RestoreFromTrash: ImageVector by lazy {
        strokeIcon(
            name = "RestoreFromTrash",
            d = "M4,7 L20,7 M9,7 L9,4 L15,4 L15,7 " +
                "M6,7 L7,19 A2,2 0 0,0 9,21 L15,21 A2,2 0 0,0 17,19 L18,7 " +
                "M12,17 L12,11 M9.5,13.5 L12,11 L14.5,13.5",
        )
    }

    val RotateLeft: ImageVector by lazy {
        strokeIcon(
            name = "RotateLeft",
            d = "M4,12 A8,8 0 1,0 6.3,6.3 L4,8.5 M4,4 L4,8.5 L8.5,8.5",
        )
    }

    val Share: ImageVector by lazy {
        strokeIcon(
            name = "Share",
            d = "M18,5.5 A2.5,2.5 0 1,0 18,5.49 Z " +
                "M6,12 A2.5,2.5 0 1,0 6,11.99 Z " +
                "M18,18.5 A2.5,2.5 0 1,0 18,18.49 Z " +
                "M8.2,10.8 L15.8,6.7 M8.2,13.2 L15.8,17.3",
        )
    }

    val Tag: ImageVector by lazy {
        strokeIcon(
            name = "Tag",
            d = "M5,9 L20,9 M4,15 L19,15 M10,4 L8,20 M16,4 L14,20",
        )
    }

    val Unarchive: ImageVector by lazy {
        strokeIcon(
            name = "Unarchive",
            d = "M3,4 L21,4 L21,8 L3,8 Z M5,8 L5,19 A2,2 0 0,0 7,21 L17,21 A2,2 0 0,0 19,19 L19,8 " +
                "M12,17 L12,11.5 M9.5,14 L12,11.5 L14.5,14",
        )
    }

    val Undo: ImageVector by lazy {
        strokeIcon(
            name = "Undo",
            d = "M9,6 L4,11 L9,16 M4,11 L15,11 A5,5 0 0,1 15,21 L13,21",
            autoMirror = true,
        )
    }

    val Visibility: ImageVector by lazy {
        strokeIcon(
            name = "Visibility",
            d = "M2,12 C4.5,7.5 8,5.5 12,5.5 C16,5.5 19.5,7.5 22,12 C19.5,16.5 16,18.5 12,18.5 C8,18.5 4.5,16.5 2,12 Z " +
                "M12,9 A3,3 0 1,0 12,15 A3,3 0 1,0 12,9 Z",
        )
    }

    val VisibilityOff: ImageVector by lazy {
        strokeIcon(
            name = "VisibilityOff",
            d = "M2,12 C4.5,7.5 8,5.5 12,5.5 C13.5,5.5 15,5.9 16.3,6.6 " +
                "M22,12 C20.4,14.9 18.2,16.9 15.6,17.8 " +
                "M10.4,18.4 C6.8,17.9 3.8,15.6 2,12 " +
                "M9.9,9.9 A3,3 0 0,0 14.1,14.1 " +
                "M3.5,3.5 L20.5,20.5",
        )
    }
}

private fun fillIcon(
    name: String,
    d: String,
    autoMirror: Boolean = false,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    fill = SolidColor(Color.Black),
).build()

private fun strokeIcon(
    name: String,
    d: String,
    strokeWidth: Float = 2f,
    autoMirror: Boolean = false,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = strokeWidth,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
).build()

private fun fillAndStrokeIcon(
    name: String,
    fillPath: String?,
    strokePath: String,
    strokeWidth: Float = 2f,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    if (fillPath != null) {
        addPath(
            pathData = PathParser().parsePathString(fillPath).toNodes(),
            fill = SolidColor(Color.Black),
        )
    }
    addPath(
        pathData = PathParser().parsePathString(strokePath).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}.build()
