package raito.theme

// RK --> Generated from Theme Studio's decorations.ts so both draw the same art. Regenerate, do not hand edit.
internal data class DecorLayer(val path: String, val color: String, val stroke: Boolean)
internal data class DecorSpec(
    val id: String, val layout: String, val anim: String,
    val layers: List<DecorLayer>, val tints: List<String>, val cap: String,
)

internal val decorTable: Map<String, DecorSpec> = listOf(
    DecorSpec("christmas.lights", "garland", "twinkle", listOf(DecorLayer("M12 7C16 7 18 11 18 14C18 19 15 22 12 22C9 22 6 19 6 14C6 11 8 7 12 7Z", "#E53935", false), DecorLayer("M9.5 3h5v4.5h-5z", "#9E9E9E", false)), listOf("#E53935", "#2E9E55", "#FFC83D", "#42A5F5"), ""),
    DecorSpec("christmas.baubles", "hang", "sway", listOf(DecorLayer("M3.5 13.5a8.5 8.5 0 1 0 17.0 0a8.5 8.5 0 1 0 -17.0 0z", "#E53935", false), DecorLayer("M9.5 2h5v4h-5z", "#FFC83D", false), DecorLayer("M7 12C8 9 10 8 12 8", "#FFFFFF", true)), listOf("#E53935", "#FFC83D", "#2E9E55"), ""),
    DecorSpec("christmas.holly", "corners", "pulse", listOf(DecorLayer("M12 13C9 6 4 5 1 7C4 8 3 11 5 12C4 14 4 16 5 18C7 15 10 16 12 13Z M12 13C15 6 20 5 23 7C20 8 21 11 19 12C20 14 20 16 19 18C17 15 14 16 12 13Z", "#2E9E55", false), DecorLayer("M9 11a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM7.5 15a2.5 2.5 0 1 0 5.0 0a2.5 2.5 0 1 0 -5.0 0zM12.0 15a2.5 2.5 0 1 0 5.0 0a2.5 2.5 0 1 0 -5.0 0z", "#E53935", false)), listOf("#2E9E55", "#3DB868", "#276E45"), ""),
    DecorSpec("christmas.snowcap", "cap", "none", listOf(DecorLayer("", "#FFFFFF", false)), listOf(), "drip"),
    DecorSpec("christmas.snowflakes", "inside", "drift", listOf(DecorLayer("M12 2V22M3.3 7L20.7 17M3.3 17L20.7 7M9 3L12 6L15 3M9 21L12 18L15 21", "#FFFFFF", true)), listOf("#FFFFFF", "#DCEBFF", "#F0F6FF"), ""),
    DecorSpec("christmas.icicles", "cap", "none", listOf(DecorLayer("", "#BEE3FF", false)), listOf(), "arch"),
    DecorSpec("christmas.ribbon", "corners", "pulse", listOf(DecorLayer("M12 11L3 5C1 7 1 15 3 17ZM12 11L21 5C23 7 23 15 21 17ZM10 12L6 22L10 21L12 23L12 13ZM14 12L18 22L14 21L12 23L12 13Z", "#C9A227", false), DecorLayer("M9 11a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "#E53935", false)), listOf("#C9A227", "#E53935"), ""),
    DecorSpec("christmas.candycanes", "hang", "sway", listOf(DecorLayer("M9 21V9C9 5 12 3 15 4C18 5 18 9 14 9H9", "#FFFFFF", false), DecorLayer("M9 9C9 7 10.5 6 12 6", "#E53935", true)), listOf("#E53935", "#2E9E55"), ""),
    DecorSpec("halloween.pumpkins", "garland", "bob", listOf(DecorLayer("M12 6C16 4 23 7 23 14C23 21 16 23 12 21C8 23 1 21 1 14C1 7 8 4 12 6Z", "#FF8A1F", false), DecorLayer("M11 6C11 4 12 2 15 2L15 4C14 4 13 5 13 6Z", "#2E9E55", false), DecorLayer("M6 12l4 0l-2-3zM14 12l4 0l-2-3zM6 15C9 19 15 19 18 15L15 16L13.5 15L12 17L10.5 15L9 16Z", "#3A1C00", false)), listOf("#FF8A1F", "#E8730F", "#FFA64D"), ""),
    DecorSpec("halloween.spiders", "hang", "sway", listOf(DecorLayer("M7 13a5 5 0 1 0 10 0a5 5 0 1 0 -10 0zM9 7.5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "#9C7BC4", false), DecorLayer("M8 11L3 8L2 12M8 13L2 14L2 18M8 15L4 18L5 22M16 11L21 8L22 12M16 13L22 14L22 18M16 15L20 18L19 22", "#9C7BC4", true)), listOf("#9C7BC4", "#6B4FA0", "#C49BE0"), ""),
    DecorSpec("halloween.webs", "corners", "pulse", listOf(DecorLayer("M12 12L12 1M12 12L20 4M12 12L23 12M12 12L20 20M12 12L12 23M12 12L4 20M12 12L1 12M12 12L4 4M12 6L16 8L18 12L16 16L12 18L8 16L6 12L8 8ZM12 2L19 5L22 12L19 19L12 22L5 19L2 12L5 5Z", "#B9AFC8", true)), listOf("#B9AFC8", "#D8D2E0"), ""),
    DecorSpec("halloween.slime", "cap", "none", listOf(DecorLayer("", "#7BD635", false)), listOf(), "drip"),
    DecorSpec("halloween.bats", "inside", "drift", listOf(DecorLayer("M12 10L13.5 7L14 11C17 7 21 7 23 9C20 9 19 12 19 15C17 13 15 13.5 15 16C13.5 14 10.5 14 9 16C9 13.500 7 13 5 15C5 12 4 9 1 9C3 7 7 7 10 11L10.500 7Z", "#B79CFF", false)), listOf("#B79CFF", "#8F6AE0", "#D6C2FF"), ""),
    DecorSpec("halloween.candycorn", "garland", "bob", listOf(DecorLayer("M12 4L17 14H7Z M8 14H16L14.5 19H9.5Z M9.5 19H14.5L13 22H11Z", "#FFC83D", false)), listOf("#FFC83D", "#FF8A1F", "#FFFFFF"), ""),
    DecorSpec("halloween.moon", "corners", "pulse", listOf(DecorLayer("M15 2C9.5 2.6 5.5 7.3 5.5 12.8C5.5 18.6 10.2 23 15.8 22.5C12.5 21 10 17.6 10 13.6C10 9 12.4 5 15 2Z", "#F0DBFF", false), DecorLayer("M5 9L7 7L8 9C9.5 7 11.5 7 12.5 8.5C11 8.5 10.5 9.8 10.5 11C9.5 10 8.5 10.2 8.5 11.5C7.5 10.5 6.5 10.7 6.5 12C5.5 10.6 4.5 10.7 3.5 11.5C4 10 4.5 9.6 5 9Z", "#4B2670", false)), listOf("#F0DBFF", "#9C7BC4"), ""),
    DecorSpec("ramadan.lanterns", "hang", "sway", listOf(DecorLayer("M12 2L16 7H8ZM8 7H16L19 12L16 19H8L5 12ZM9 19H15L13.5 23H10.5Z", "#D9A93E", false), DecorLayer("M9.5 9H14.5L16 12.5L14 17H10L8 12.5Z", "#FFE9A8", false)), listOf("#D9A93E", "#C98A1F", "#E8C168"), ""),
    DecorSpec("ramadan.crescents", "corners", "pulse", listOf(DecorLayer("M14 2C8 3 4 7 4 12C4 18 9 22 14 22C17 22 20 21 21 18C15 20 9 17 9 11C9 7 11 4 14 2Z", "#E8C46A", false), DecorLayer("M12.0 8.0L13.1 10.5L15.8 10.8L13.7 12.6L14.4 15.2L12.0 13.8L9.6 15.2L10.3 12.6L8.2 10.8L10.9 10.5Z", "#FFF1C2", false)), listOf("#E8C46A", "#F3D889"), ""),
    DecorSpec("ramadan.stars", "garland", "twinkle", listOf(DecorLayer("M12.0 2.0L14.6 8.4L21.5 8.9L16.3 13.4L17.9 20.1L12.0 16.5L6.1 20.1L7.7 13.4L2.5 8.9L9.4 8.4Z", "#E8C46A", false)), listOf("#E8C46A", "#FFF1C2", "#D9A93E"), ""),
    DecorSpec("ramadan.arches", "cap", "none", listOf(DecorLayer("", "#D9A93E", false)), listOf(), "arch"),
    DecorSpec("ramadan.sparkles", "inside", "twinkle", listOf(DecorLayer("M12.0 1.0L13.8 10.2L23.0 12.0L13.8 13.8L12.0 23.0L10.2 13.8L1.0 12.0L10.2 10.2Z", "#FFF1C2", false)), listOf("#FFF1C2", "#E8C46A", "#FFFFFF"), ""),
    DecorSpec("ramadan.beads", "hang", "sway", listOf(DecorLayer("M12 2a2 2 0 1 0 0 4a2 2 0 1 0 0 -4zM12 7a2 2 0 1 0 0 4a2 2 0 1 0 0 -4zM12 12a2 2 0 1 0 0 4a2 2 0 1 0 0 -4zM12 17a2.6 2.6 0 1 0 0 5.2a2.6 2.6 0 1 0 0 -5.2z", "#D9A93E", false)), listOf("#D9A93E", "#E8C46A", "#24406E"), ""),
    DecorSpec("ramadan.minaret", "cap", "none", listOf(DecorLayer("", "#24406E", false)), listOf(), "arch"),
    DecorSpec("valentine.garland", "garland", "bob", listOf(DecorLayer("M12 21C5 16 2 12.5 2 8.5C2 5.5 4.3 3 7.3 3C9.3 3 11 4.1 12 5.8C13 4.1 14.7 3 16.7 3C19.7 3 22 5.5 22 8.5C22 12.5 19 16 12 21Z", "#FF5C8A", false)), listOf("#FF5C8A", "#E53965", "#FFB1C8"), ""),
    DecorSpec("valentine.hanging", "hang", "sway", listOf(DecorLayer("M12 21C5 16 2 12.5 2 8.5C2 5.5 4.3 3 7.3 3C9.3 3 11 4.1 12 5.8C13 4.1 14.7 3 16.7 3C19.7 3 22 5.5 22 8.5C22 12.5 19 16 12 21Z", "#E53965", false)), listOf("#E53965", "#FF8FB0", "#FF5C8A"), ""),
    DecorSpec("valentine.bows", "corners", "pulse", listOf(DecorLayer("M12 11L3 5C1 7 1 15 3 17ZM12 11L21 5C23 7 23 15 21 17ZM10 12L6 22L10 21L12 23L12 13ZM14 12L18 22L14 21L12 23L12 13Z", "#FF5C8A", false), DecorLayer("M9 11a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "#E53965", false)), listOf("#FF5C8A", "#FF8FB0"), ""),
    DecorSpec("valentine.frosting", "cap", "none", listOf(DecorLayer("", "#FF9EBB", false)), listOf(), "round"),
    DecorSpec("valentine.petals", "inside", "drift", listOf(DecorLayer("M12 3C18 7 20 13 12 21C4 13 6 7 12 3Z", "#FF7AA2", false)), listOf("#FF7AA2", "#FFB1C8", "#E53965"), ""),
    DecorSpec("valentine.arrows", "inside", "drift", listOf(DecorLayer("M2 22L16 8M16 8L12 8.5M16 8L15.5 12", "#FF5C8A", true), DecorLayer("M18 6a2 2 0 1 0 0 4a2 2 0 1 0 0 -4z", "#E53965", false)), listOf("#FF5C8A", "#E53965"), ""),
    DecorSpec("valentine.lace", "cap", "none", listOf(DecorLayer("", "#FFD9E2", false)), listOf(), "round"),
).associateBy { it.id }
// RK <--
