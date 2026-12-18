# 0005: MapLibre OpenGL package inside `AndroidView`

**Status.** Accepted, 2026-12-16.

**Context.** MapLibre ships Vulkan and OpenGL ES packages. The default is Vulkan. Release 13.8.0 alone fixes many Vulkan-only drawing bugs. A Compose wrapper exists but is pre-1.0.

**Decision.** Use `android-sdk-opengl` 13.8.0 and wrap `MapView` in one composable that the app owns.

**Consequences.** Wider device support and a smaller package. Vulkan may draw faster on new phones. Changing later means changing one dependency line and repeating the map tests.
