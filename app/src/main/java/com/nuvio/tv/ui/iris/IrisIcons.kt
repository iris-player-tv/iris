package com.nuvio.tv.ui.iris

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Les icones d'Iris : Lucide (licence ISC), trait 2 sur une grille de 24, bouts et angles
 * arrondis -- la famille que le Design System impose. Elles sont dessinees au trait, la ou
 * les icones Material d'Arc sont pleines : c'est ce qui donnait a la barre et aux boutons un
 * air different de la maquette. `Play` est plein : c'est le triangle du bouton principal.
 *
 * Fichier genere depuis lucide-static 0.460.0 ; ne pas retoucher les traces a la main.
 */
object IrisIcons {
    val Home: ImageVector by lazy { lucide("Home", false,
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
        "M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
    ) }
    val Search: ImageVector by lazy { lucide("Search", false,
        "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z",
        "m21 21-4.3-4.3"
    ) }
    val Layers: ImageVector by lazy { lucide("Layers", false,
        "m12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83Z",
        "m22 17.65-9.17 4.16a2 2 0 0 1-1.66 0L2 17.65",
        "m22 12.65-9.17 4.16a2 2 0 0 1-1.66 0L2 12.65"
    ) }
    val Bookmark: ImageVector by lazy { lucide("Bookmark", false,
        "m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z"
    ) }
    /** Le meme marque-page, plein : le titre est dans la bibliotheque. */
    val BookmarkFilled: ImageVector by lazy { lucide("BookmarkFilled", true,
        "m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z"
    ) }
    val Check: ImageVector by lazy { lucide("Check", false,
        "M20 6 9 17l-5-5"
    ) }
    val Star: ImageVector by lazy { lucide("Star", true,
        "M12 2 L15.09 8.26 L22 9.27 L17 14.14 L18.18 21.02 L12 17.77 L5.82 21.02 L7 14.14 L2 9.27 L8.91 8.26 Z"
    ) }
    val Live: ImageVector by lazy { lucide("Live", false,
        "M4.9 19.1C1 15.2 1 8.8 4.9 4.9",
        "M7.8 16.2c-2.3-2.3-2.3-6.1 0-8.5",
        "M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
        "M16.2 7.8c2.3 2.3 2.3 6.1 0 8.5",
        "M19.1 4.9C23 8.8 23 15.1 19.1 19"
    ) }
    val Play: ImageVector by lazy { lucide("Play", true,
        "M6 3 L20 12 L6 21 L6 3z"
    ) }
    val Info: ImageVector by lazy { lucide("Info", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
        "M12 16v-4",
        "M12 8h.01"
    ) }
    val Settings: ImageVector by lazy { lucide("Settings", false,
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z"
    ) }
    val Resume: ImageVector by lazy { lucide("Resume", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
        "M10 8 L16 12 L10 16 L10 8z"
    ) }
    val Calendar: ImageVector by lazy { lucide("Calendar", false,
        "M8 2v4",
        "M16 2v4",
        "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M3 10h18",
        "M8 14h.01",
        "M12 14h.01",
        "M16 14h.01",
        "M8 18h.01",
        "M12 18h.01",
        "M16 18h.01"
    ) }

    val Monitor: ImageVector by lazy { lucide("Monitor", false,
        "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
        "M8 21h8",
        "M12 17v4"
    ) }
    val Sliders: ImageVector by lazy { lucide("Sliders", false,
        "M21 4h-7",
        "M10 4H3",
        "M21 12h-9",
        "M8 12H3",
        "M21 20h-5",
        "M12 20H3",
        "M14 2v4",
        "M8 10v4",
        "M16 18v4"
    ) }
    val HardDrive: ImageVector by lazy { lucide("HardDrive", false,
        "M22 12H2",
        "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z",
        "M6 16h.01",
        "M10 16h.01"
    ) }
    val User: ImageVector by lazy { lucide("User", false,
        "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
        "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z"
    ) }
    val ChevronRight: ImageVector by lazy { lucide("ChevronRight", false,
        "m9 18 6-6-6-6"
    ) }
    val Film: ImageVector by lazy { lucide("Film", false,
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M7 3v18",
        "M3 7.5h4",
        "M3 12h18",
        "M3 16.5h4",
        "M17 3v18",
        "M17 7.5h4",
        "M17 16.5h4"
    ) }
    val Palette: ImageVector by lazy { lucide("Palette", false,
        "M13.5 6.5h.01",
        "M17.5 10.5h.01",
        "M8.5 7.5h.01",
        "M6.5 12.5h.01",
        "M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z"
    ) }
    val Wifi: ImageVector by lazy { lucide("Wifi", false,
        "M12 20h.01",
        "M2 8.82a15 15 0 0 1 20 0",
        "M5 12.859a10 10 0 0 1 14 0",
        "M8.5 16.429a5 5 0 0 1 7 0"
    ) }
    val Wrench: ImageVector by lazy { lucide("Wrench", false,
        "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"
    ) }
    val Archive: ImageVector by lazy { lucide("Archive", false,
        "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-18a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z",
        "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
        "M10 12h4"
    ) }

    /** Lecteur (maquette 11) et episodes (maquette 07). */
    val Pause: ImageVector by lazy { lucide("Pause", true,
        "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z"
    ) }
    val RotateCcw: ImageVector by lazy { lucide("RotateCcw", false,
        "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
        "M3 3v5h5"
    ) }
    val RotateCw: ImageVector by lazy { lucide("RotateCw", false,
        "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8",
        "M21 3v5h-5"
    ) }
    val ArrowLeft: ImageVector by lazy { lucide("ArrowLeft", false,
        "m12 19-7-7 7-7",
        "M19 12H5"
    ) }
    val Captions: ImageVector by lazy { lucide("Captions", false,
        "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z",
        "M7 15h4M15 15h2M7 11h2M13 11h4"
    ) }
    val Headphones: ImageVector by lazy { lucide("Headphones", false,
        "M3 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a9 9 0 0 1 18 0v7a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3"
    ) }
    val Chapters: ImageVector by lazy { lucide("Chapters", false,
        "M3 12h.01", "M3 18h.01", "M3 6h.01", "M8 12h13", "M8 18h13", "M8 6h13"
    ) }
    val SkipForward: ImageVector by lazy { lucide("SkipForward", false,
        "M5 4l10 8-10 8z",
        "M19 5v14"
    ) }
    val SkipBack: ImageVector by lazy { lucide("SkipBack", false,
        "M19 20 9 12l10-8z",
        "M5 19V5"
    ) }
    val Volume: ImageVector by lazy { lucide("Volume2", false,
        "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
        "M16 9a5 5 0 0 1 0 6",
        "M19.364 18.364a9 9 0 0 0 0-12.728"
    ) }
    val SubtitleBubble: ImageVector by lazy { lucide("MessageSquareText", false,
        "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z",
        "M13 8H7",
        "M17 12H7"
    ) }
    val Ellipsis: ImageVector by lazy { lucide("Ellipsis", false,
        "M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
        "M18 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
        "M4 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0"
    ) }
    val Aspect: ImageVector by lazy { lucide("RectangleHorizontal", false,
        "M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z",
        "M6 10v-1h2",
        "M18 14v1h-2"
    ) }
    val Gauge: ImageVector by lazy { lucide("Gauge", false,
        "m12 14 4-4",
        "M3.34 19a10 10 0 1 1 17.32 0"
    ) }
    val Mic: ImageVector by lazy { lucide("Mic", false,
        "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z",
        "M19 10v2a7 7 0 0 1-14 0v-2",
        "M12 19v3"
    ) }
    val History: ImageVector by lazy { lucide("History", false,
        "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
        "M3 3v5h5",
        "M12 7v5l4 2"
    ) }
    val Compass: ImageVector by lazy { lucide("Compass", false,
        "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z",
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z"
    ) }
    val Sparkles: ImageVector by lazy { lucide("Sparkles", false,
        "M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z",
        "M20 3v4", "M22 5h-4", "M4 17v2", "M5 18H3"
    ) }
    val Close: ImageVector by lazy { lucide("Close", false, "M18 6 6 18", "m6 6 12 12") }
    val Tv: ImageVector by lazy { lucide("Tv", false,
        "M4 7h16a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z",
        "M17 2l-5 5-5-5"
    ) }
    val ListVideo: ImageVector by lazy { lucide("ListVideo", false,
        "M12 12H3", "M16 6H3", "M12 18H3", "m16 12 5 3-5 3v-6Z"
    ) }

    /** Univers (maquettes 18-19) et Ce soir (maquettes 15-16). */
    val Clock: ImageVector by lazy { lucide("Clock", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 6v6l4 2"
    ) }
    val Circle: ImageVector by lazy { lucide("Circle", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z"
    ) }
    val Smile: ImageVector by lazy { lucide("Smile", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M8 14s1.5 2 4 2 4-2 4-2", "M9 9h.01", "M15 9h.01"
    ) }
    val Shuffle: ImageVector by lazy { lucide("Shuffle", false,
        "m18 14 4 4-4 4", "m18 2 4 4-4 4",
        "M2 18h1.4c1.3 0 2.5-.6 3.3-1.7l6.1-8.6c.7-1.1 2-1.7 3.3-1.7H22",
        "M2 6h1.9c1.5 0 2.9.9 3.6 2.2", "M22 18h-5.9c-1.3 0-2.6-.7-3.3-1.8l-.5-.8"
    ) }
    val Gem: ImageVector by lazy { lucide("Gem", false,
        "M6 3h12l4 6-10 13L2 9Z", "M11 3 8 9l4 13 4-13-3-6", "M2 9h20"
    ) }
    val Users: ImageVector by lazy { lucide("Users", false,
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
        "M22 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75"
    ) }
    val Ghost: ImageVector by lazy { lucide("Ghost", false,
        "M9 10h.01", "M15 10h.01",
        "M12 2a8 8 0 0 0-8 8v12l3-3 2.5 2.5L12 19l2.5 2.5L17 19l3 3V10a8 8 0 0 0-8-8z"
    ) }

    /** Fiche (actions) et « Mes preferences » -- maquettes du 15/12. */
    val Bell: ImageVector by lazy { lucide("Bell", false,
        "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9",
        "M10.3 21a1.94 1.94 0 0 0 3.4 0"
    ) }
    /** La meme cloche qui sonne : le titre est guette. */
    val BellRing: ImageVector by lazy { lucide("BellRing", false,
        "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9",
        "M10.3 21a1.94 1.94 0 0 0 3.4 0",
        "M4 2C2.8 3.7 2 5.7 2 8",
        "M22 8c0-2.3-.8-4.3-2-6"
    ) }
    val Heart: ImageVector by lazy { lucide("Heart", false,
        "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"
    ) }
    val HeartFilled: ImageVector by lazy { lucide("HeartFilled", true,
        "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"
    ) }
    val CircleCheck: ImageVector by lazy { lucide("CircleCheck", false,
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m9 12 2 2 4-4"
    ) }
    val ThumbsUp: ImageVector by lazy { lucide("ThumbsUp", false,
        "M7 10v12",
        "M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z"
    ) }
    val ThumbsDown: ImageVector by lazy { lucide("ThumbsDown", false,
        "M17 14V2",
        "M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z"
    ) }
    val SquarePlay: ImageVector by lazy { lucide("SquarePlay", false,
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "m9 8 6 4-6 4Z"
    ) }
    val StarOutline: ImageVector by lazy { lucide("StarOutline", false,
        "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z"
    ) }
    val Grip: ImageVector by lazy { lucide("GripVertical", false,
        "M8 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M8 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M8 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        "M14 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M14 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M14 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z"
    ) }
    val LayoutGrid: ImageVector by lazy { lucide("LayoutGrid", false,
        "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z"
    ) }
    val Languages: ImageVector by lazy { lucide("Languages", false,
        "m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6"
    ) }
    val ArrowUpDown: ImageVector by lazy { lucide("ArrowUpDown", false,
        "m21 16-4 4-4-4", "M17 20V4", "m3 8 4-4 4 4", "M7 4v16"
    ) }
    val Undo: ImageVector by lazy { lucide("Undo2", false,
        "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11"
    ) }
    val AudioLines: ImageVector by lazy { lucide("AudioLines", false,
        "M2 10v3", "M6 6v11", "M10 3v18", "M14 8v7", "M18 5v13", "M22 10v3"
    ) }
    val Database: ImageVector by lazy { lucide("Database", false,
        "M3 5a9 3 0 1 0 18 0a9 3 0 1 0 -18 0z", "M3 5V19A9 3 0 0 0 21 19V5", "M3 12A9 3 0 0 0 21 12"
    ) }
    val ChevronLeft: ImageVector by lazy { lucide("ChevronLeft", false, "m15 18-6-6 6-6") }
    val ChevronUp: ImageVector by lazy { lucide("ChevronUp", false, "m18 15-6-6-6 6") }
    val ChevronDown: ImageVector by lazy { lucide("ChevronDown", false, "m6 9 6 6 6-6") }
    val Clapperboard: ImageVector by lazy { lucide("Clapperboard", false,
        "M20.2 6 3 11l-.9-2.4c-.3-1.1.3-2.2 1.3-2.5l13.5-4c1.1-.3 2.2.3 2.5 1.3Z", "m6.2 5.3 3.1 3.9", "m12.4 3.4 3.1 4",
        "M3 11h18v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z"
    ) }

    /**
     * Le « double D » des pastilles Dolby Vision et Atmos (maquette 01) : deux D pleins,
     * arrondis face a face. Dessine ici, 44 x 24 ; il se teinte comme une icone.
     */
    val DolbyMark: ImageVector by lazy {
        ImageVector.Builder("IrisDolbyMark", 44.dp, 24.dp, 44f, 24f).apply {
            addPath(
                pathData = addPathNodes("M2 3h9a9 9 0 0 1 0 18H2zM42 3h-9a9 9 0 0 0 0 18h9z"),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    private fun lucide(name: String, filled: Boolean, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder("Iris$name", 24.dp, 24.dp, 24f, 24f)
        val ink = SolidColor(Color.Black)
        paths.forEach { d ->
            builder.addPath(
                pathData = addPathNodes(d),
                fill = if (filled) ink else null,
                stroke = ink,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }
}
