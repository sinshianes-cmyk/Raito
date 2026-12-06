package raito.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Shared layout tokens for the DropSauce-style card look. */
object Dimens {
    val MarginNormal = 16.dp
    val MarginSmall = 8.dp
    val ListSpacing = 8.dp
    val ListSpacingLarge = 12.dp
    val GridOuter = 2.dp
    val CoverCorner = 12.dp
    val CoverCornerLarge = 16.dp
    val TileCorner = 20.dp
    val CornerLarge = 24.dp
    val SheetCorner = 32.dp
    val SelectionStroke = 2.dp
    val SelectorCorner = 12.dp
    val ListCoverSize = 48.dp
    val ListItemMinHeight = 48.dp
    val ListCoverMarginVertical = 12.dp
    val ListCoverMarginStart = 12.dp
    val ListTextMarginStart = 16.dp
    val GridScrimHeight = 72.dp

    val CoverShape = RoundedCornerShape(CoverCorner)
    val CoverShapeLarge = RoundedCornerShape(CoverCornerLarge)
    val CoverShapeXL = RoundedCornerShape(24.dp)
    val SelectorShape = RoundedCornerShape(SelectorCorner)

    /** Cover corner in the active design style: the Material 3 rounding. */
    @Composable
    fun coverShape(): Shape = CoverShape

    @Composable
    fun coverShapeLarge(): Shape = CoverShapeLarge
}
