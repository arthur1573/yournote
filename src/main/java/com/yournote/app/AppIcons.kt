package com.yournote.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Minimal icon set that replaces androidx material-icons-extended (its
 * classes.jar is ~37 MB and dominates the R8 input of every release build).
 *
 * Path data comes from the Material Design icon set (Apache-2.0 license),
 * rendered in a 24x24 viewport. Only the icons actually used by this app are
 * kept here; everything else can be added back as needed.
 */
object AppIcons {

    private fun materialIcon(name: String, pathData: String): ImageVector {
        val nodes = PathParser().parsePathString(pathData).toNodes()
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = nodes,
            fill = SolidColor(Color.Black)
        ).build()
    }

    /** Open eye: reading mode. */
    val Visibility = materialIcon(
        "AppIcons.Visibility",
        "M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5c-1.73,-4.39 -6,-7.5 -11,-7.5zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z"
    )

    /** Pencil: edit mode. */
    val Edit = materialIcon(
        "AppIcons.Edit",
        "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83 3.75,3.75 1.83,-1.83z"
    )

    /** Price-tag shape: note tags. */
    val Label = materialIcon(
        "AppIcons.Label",
        "M17.63,5.84C17.27,5.33 16.67,5 16,5L5,5.01C3.9,5.01 3,5.9 3,7v10c0,1.1 0.9,1.99 2,1.99L16,19c0.67,0 1.27,-0.33 1.63,-0.84L22,12l-4.37,-6.16z"
    )

    /** Clock with a backward arrow: version history. */
    val History = materialIcon(
        "AppIcons.History",
        "M13,3c-4.97,0 -9,4.03 -9,9L1,12l3.89,3.89 0.07,0.14L9,12L6,12c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08L13.5,8L12,8z"
    )

    /** Sheet of paper with lines: plain-text export. */
    val Description = materialIcon(
        "AppIcons.Description",
        "M14,2H6c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z"
    )

    /** Curved arrow pointing left: undo an edit. */
    val Undo = materialIcon(
        "AppIcons.Undo",
        "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z"
    )

    /** Curved arrow pointing right: redo an edit. */
    val Redo = materialIcon(
        "AppIcons.Redo",
        "M18.4,10.6C16.55,8.99 14.15,8 11.5,8c-4.65,0 -8.58,3.03 -9.96,7.22L3.9,16c1.05,-3.19 4.05,-5.5 7.6,-5.5 1.95,0 3.73,0.72 5.12,1.88L13,16h9V7l-3.6,3.6z"
    )

    /** Two overlapping sheets: copy the whole note to the clipboard. */
    val Copy = materialIcon(
        "AppIcons.Copy",
        "M16,1L4,1c-1.1,0 -1.99,0.9 -1.99,2L2,17h2L4,3h12L16,1zM19,5L8,5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2L21,7c0,-1.1 -0.9,-2 -2,-2zM19,21L8,21L8,7h11L19,21z"
    )

    /** Analog clock face: insert date/time. */
    val Schedule = materialIcon(
        "AppIcons.Schedule",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"
    )

    /** Stacked trays: storage / data. */
    val Storage = materialIcon(
        "AppIcons.Storage",
        "M2,20h20v-4H2V20zM4,17h2v2H4V17zM2,4v4h20V4H2zM6,7H4V5h2V7zM2,14h20v-4H2V14zM4,11h2v2H4V11z"
    )

    /** Three horizontal lines: sort ordering. */
    val Sort = materialIcon(
        "AppIcons.Sort",
        "M3,18h6v-2H3V18zM3,6v2h18V6H3zM3,13h12v-2H3V13z"
    )

    /** Artist palette: appearance / theme color. */
    val Palette = materialIcon(
        "AppIcons.Palette",
        "M12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9c0.83,0 1.5,-0.67 1.5,-1.5 0,-0.39 -0.15,-0.74 -0.39,-1.01 -0.23,-0.26 -0.38,-0.61 -0.38,-0.99 0,-0.83 0.67,-1.5 1.5,-1.5H16c2.76,0 5,-2.24 5,-5 0,-4.42 -4.03,-8 -9,-8zM6.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,9 6.5,9 8,9.67 8,10.5 7.33,12 6.5,12zM9.5,8C8.67,8 8,7.33 8,6.5S8.67,5 9.5,5 11,5.67 11,6.5 10.33,8 9.5,8zM14.5,8c-0.83,0 -1.5,-0.67 -1.5,-1.5S13.67,5 14.5,5 16,5.67 16,6.5 15.33,8 14.5,8zM17.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S16.67,9 17.5,9 19,9.67 19,10.5 18.33,12 17.5,12z"
    )

    /** Document with "PDF": export to PDF. */
    val PictureAsPdf = materialIcon(
        "AppIcons.PictureAsPdf",
        "M20,2H8C6.9,2 6,2.9 6,4v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2zM20,16H8V4h12V16zM16,9h-2v3h2c0.55,0 1,-0.45 1,-1v-1C17,9.45 16.55,9 16,9zM12,6h-2v6h2V6zM18,10h-1v1h1V10zM4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z"
    )

    /** Globe: language setting. */
    val Language = materialIcon(
        "AppIcons.Language",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12 22,6.48 17.52,2 11.99,2zM19.23,15h-2.88c-0.22,-1.3 -0.64,-2.56 -1.24,-3.73 1.53,-0.63 2.91,-1.52 4.06,-2.62 0.51,1.25 0.79,2.62 0.79,4.02 0,0.79 -0.07,1.56 -0.19,2.31zM18.58,6.22c-1.11,1.06 -2.44,1.92 -3.92,2.52 -0.53,-0.98 -1.17,-1.9 -1.9,-2.73 1.95,-0.47 3.78,-1.14 5.4,-2.04 0.18,0.71 0.29,1.45 0.29,2.2 0,0.02 0.01,0.04 0.01,0.05zM12,4.08c1.08,1.4 1.96,2.95 2.61,4.59 -0.86,0.22 -1.74,0.34 -2.65,0.34 -0.9,0 -1.78,-0.12 -2.64,-0.34 0.66,-1.64 1.54,-3.19 2.61,-4.59zM9.4,8.74c-1.48,-0.61 -2.81,-1.47 -3.92,-2.53 0.14,-0.73 0.31,-1.43 0.55,-2.08 1.61,0.89 3.43,1.56 5.38,2.04 -0.73,0.83 -1.37,1.75 -1.9,2.73zM4.77,9.65c1.15,1.1 2.53,1.99 4.06,2.62 -0.6,1.17 -1.02,2.43 -1.24,3.73H4.77C4.26,15.02 4,13.54 4,12c0,-0.79 0.07,-1.56 0.19,-2.31 -0.06,-0.02 -0.11,-0.02 -0.16,-0.04zM12,19.92c-1.07,-1.4 -1.95,-2.94 -2.6,-4.58 0.85,0.22 1.73,0.34 2.62,0.34 0.9,0 1.78,-0.12 2.64,-0.34 -0.66,1.63 -1.54,3.18 -2.61,4.58zM15.48,13.37c-0.19,0.93 -0.48,1.83 -0.86,2.68 -0.4,0.65 -0.87,1.26 -1.39,1.82 1.62,-0.42 3.12,-1.16 4.42,-2.15 -0.53,-0.62 -1.13,-1.18 -1.79,-1.67 -0.13,-0.22 -0.26,-0.44 -0.38,-0.68z"
    )

    /** "Aa" text sizes: font size setting. */
    val FormatSize = materialIcon(
        "AppIcons.FormatSize",
        "M9,4v3h5v12h3V7h5V4H9zM3,12h3v7h3v-7h3V9H3V12z"
    )

    /** Crescent moon: dark mode setting. */
    val DarkMode = materialIcon(
        "AppIcons.DarkMode",
        "M9.37,5.51C9.19,6.15 9.1,6.82 9.1,7.5c0,4.08 3.32,7.4 7.4,7.4 0.68,0 1.35,-0.09 1.99,-0.27C17.45,17.19 14.93,19 12,19c-3.86,0 -7,-3.14 -7,-7 0,-2.93 1.81,-5.45 4.37,-6.49zM12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9 9,-4.03 9,-9c0,-0.46 -0.04,-0.92 -0.1,-1.36 -0.98,1.37 -2.58,2.26 -4.4,2.26 -2.98,0 -5.4,-2.42 -5.4,-5.4 0,-1.81 0.89,-3.42 2.26,-4.4C12.92,3.04 12.46,3 12,3z"
    )

    /** Angle brackets: source code / acknowledgements. */
    val Code = materialIcon(
        "AppIcons.Code",
        "M9.4,16.6L4.8,12l4.6,-4.6L8,6l-6,6 6,6 1.4,-1.4zM14.6,16.6l4.6,-4.6 -4.6,-4.6L16,6l6,6 -6,6 -1.4,-1.4z"
    )

    /** Dropper: accent color setting. */
    val Colorize = materialIcon(
        "AppIcons.Colorize",
        "M20.71,5.63l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-3.12,3.12 -1.93,-1.91 -1.41,1.41 1.42,1.42L3,16.25V21h4.75l8.92,-8.92 1.42,1.42 1.41,-1.41 -1.92,-1.92 3.12,-3.12c0.4,-0.4 0.4,-1.03 0.01,-1.42zM6.92,19L5,17.08l8.06,-8.06 1.92,1.92L6.92,19z"
    )

    /** Photo frame with mountain and sun: insert an image. */
    val Image = materialIcon(
        "AppIcons.Image",
        "M21,19V5c0,-1.1 -0.9,-2 -2,-2H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14C20.1,21 21,20.1 21,19zM8.5,13.5l2.5,3.01L14.5,12l4.5,6H5L8.5,13.5z"
    )

    /** Cloud with a downward arrow: a note that lives only on the remote. */
    val CloudDownload = materialIcon(
        "AppIcons.CloudDownload",
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM14,13v4h-4v-4H7l5,5 5,-5h-3z"
    )

    /** Cloud with upward arrow: backup notes. */
    val Backup = materialIcon(
        "AppIcons.Backup",
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM14,13v4h-4v-4H7l5,-5 5,5h-3z"
    )

    /** Bold "B": toggle bold on the selection. */
    val FormatBold = materialIcon(
        "AppIcons.FormatBold",
        "M15.6,10.79c0.97,-0.67 1.65,-1.77 1.65,-2.79 0,-2.26 -1.75,-4 -4,-4H7v14h7.04c2.09,0 3.71,-1.7 3.71,-3.79 0,-1.52 -0.86,-2.82 -2.15,-3.42zM10,6.5h3c0.83,0 1.5,0.67 1.5,1.5s-0.67,1.5 -1.5,1.5h-3V6.5zM13.5,15.5H10v-3h3.5c0.83,0 1.5,0.67 1.5,1.5s-0.67,1.5 -1.5,1.5z"
    )

    /** Slanted "I": toggle italic on the selection. */
    val FormatItalic = materialIcon(
        "AppIcons.FormatItalic",
        "M10,4v3h2.21l-3.42,8H6v3h8v-3h-2.21l3.42,-8H18V4z"
    )

    /** Letter "S" crossed by a center line: toggle strikethrough. */
    val FormatStrikethrough = materialIcon(
        "AppIcons.FormatStrikethrough",
        "M 12.6 20q -1.95 0 -3.55 -1.0375T 6.725 16.175l 1.725 -0.725q 0.5 1.2 1.625 1.925t 2.525 0.725q 1.3 0 2.075 -0.675t 0.775 -1.825q 0 -0.575 -0.2375 -1.2125T 14.55 13.25h 2.1q 0.35 0.575 0.525 1.15t 0.175 1.2q 0 1.95 -1.325 3.175t -3.425 1.225ZM 2 11.75v -1.5h 20v 1.5H 2Zm 9.85 -7.9q 1.65 0 2.925 0.775t 1.875 2.15l -1.725 0.775q -0.35 -0.85 -1.1625 -1.325T 11.85 5.75q -1.225 0 -1.975 0.6t -0.75 1.65q 0 0.2 0.025 0.375t 0.075 0.375h -1.85q -0.05 -0.2 -0.075 -0.4t -0.025 -0.4q 0 -1.825 1.275 -2.9625T 11.85 3.85Z"
    )

    /** Linked-chain: insert a [[backlink]] from the note picker. */
    val Link = materialIcon(
        "AppIcons.Link",
        "M17,7h-4v2h4c1.65,0 3,1.35 3,3s-1.35,3 -3,3h-4v2h4c2.76,0 5,-2.24 5,-5S19.76,7 17,7zM11,15V9H9v6h2zM7,9H3c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-2H7c-1.65,0 -3,-1.35 -3,-3s1.35,-3 3,-3h4V9H7z"
    )

    /** Microphone: record a voice note. */
    val Mic = materialIcon(
        "AppIcons.Mic",
        "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
    )

    /** Camera: open the system camera and insert the photo into the note. */
    val Camera = materialIcon(
        "AppIcons.Camera",
        "M12,12m-3.2,0a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9z"
    )

    /** Calendar: open today's daily note. */
    val Calendar = materialIcon(
        "AppIcons.Calendar",
        "M19,3h-1V1h-2v2H8V1H6v2H5c-1.11,0 -1.99,0.9 -1.99,2L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM19,19H5V8h14v11z"
    )

    /** Play triangle: start a voice note. */
    val Play = materialIcon(
        "AppIcons.Play",
        "M8,5v14l11,-7z"
    )

    /** Pause bars: stop a voice note. */
    val Pause = materialIcon(
        "AppIcons.Pause",
        "M6,19h4V5H6v14zM14,5v14h4V5h-4z"
    )

    /** "1." numbered list: toggle a list prefix on the block. */
    val FormatListNumbered = materialIcon(
        "AppIcons.FormatListNumbered",
        "M2,17h2v0.5H3v1h1v0.5H2v1h3v-4H2v1zM3,8h1V4H2v1h1v3zM2,11h1.8L2,13.1v0.9h3v-1H3.2L5,10.9V10H2v1zM7,5v2h14V5H7zM7,19h14v-2H7v2zM7,13h14v-2H7v2z"
    )

    /** Right-pointing arrows: indent the block. */
    val FormatIndentIncrease = materialIcon(
        "AppIcons.FormatIndentIncrease",
        "M3,21h18v-2H3V21zM3,8v8l4,-4L3,8zM3,3v2h18V3H3zM11,10h12v2H11V10zM11,14h12v2H11V14zM11,6h12v2H11V6z"
    )

    /** Left-pointing arrows: outdent (reduce indent of) the block. */
    val FormatIndentDecrease = materialIcon(
        "AppIcons.FormatIndentDecrease",
        "M3,21h18v-2H3V21zM7,8v8l-4,-4L7,8zM3,3v2h18V3H3zM13,10h10v2H13V10zM13,14h10v2H13V14zM13,6h10v2H13V6z"
    )

    /** Three dots with lines: bulleted (unordered) list. */
    val FormatListBulleted = materialIcon(
        "AppIcons.FormatListBulleted",
        "M4,10.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,4.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,16.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM7,19h14v-2H7v2zM7,13h14v-2H7v2zM7,5v2h14V5H7z"
    )

    /** Checked box: toggle a to-do / checkbox list. */
    val CheckBox = materialIcon(
        "AppIcons.CheckBox",
        "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8L10,17z"
    )

    /** Push pin: pin a note to the top of the list. */
    val PushPin = materialIcon(
        "AppIcons.PushPin",
        "M16,9V4l1,0c0.55,0 1,-0.45 1,-1V2H6v1c0,0.55 0.45,1 1,1l1,0v5c0,1.66 -1.34,3 -3,3v2h5.97v7l1,1 1,-1v-7H19v-2c-1.66,0 -3,-1.34 -3,-3z"
    )
}
