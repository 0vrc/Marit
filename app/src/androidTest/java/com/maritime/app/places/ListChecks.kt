package com.maritime.app.places

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue

private val deviceDensity get() = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density

/** Fails when any text sticks out of a window [widthDp] wide that is centred in the test host, which is how a cut time or offset shows. */
fun ComposeContentTestRule.assertNoCutText(widthDp: Int) {
    waitForIdle()
    val rootWidth = onRoot().fetchSemanticsNode().size.width
    val margin = (rootWidth - widthDp * deviceDensity) / 2
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .forEach {
            val b = it.boundsInRoot
            assertTrue("text sticks out: $b in $widthDp dp", b.left >= margin - 1 && b.right <= rootWidth - margin + 1)
        }
}

fun SemanticsNodeInteraction.assertWidthAtMost(max: Dp) {
    val width = getUnclippedBoundsInRoot().let { it.right - it.left }
    assertTrue("width $width is over $max", width <= max)
}

/** The area that takes a touch, which can be larger than what is drawn. */
fun SemanticsNodeInteraction.assertTouchTargetAtLeast(minDp: Int) {
    val b = fetchSemanticsNode().touchBoundsInRoot
    assertTrue("touch area $b is under $minDp dp", b.width >= minDp * deviceDensity - 1 && b.height >= minDp * deviceDensity - 1)
}
