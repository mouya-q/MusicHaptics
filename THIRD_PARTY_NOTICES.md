# Third-party notices

- AndroidX and Jetpack Compose: Apache-2.0
- Kotlin and kotlinx.coroutines: Apache-2.0
- libxposed interfaces: see bundled license files
- LiquidGlass/backdrop sources: see `liquidglass/LICENSE-APACHE-2.0`. Selected compatible source changes from [Kyant0/AndroidLiquidGlass 2.0.2](https://github.com/Kyant0/AndroidLiquidGlass/tree/2.0.2) are backported: the per-corner refraction SDF coordinate fix from upstream [commit `3d5e0b8`](https://github.com/Kyant0/AndroidLiquidGlass/commit/3d5e0b8bf5e91201d8c1beef8a71249d4606efec), the `Paint.nativePaint` accessor migration from [commit `6390ff5`](https://github.com/Kyant0/AndroidLiquidGlass/commit/6390ff5b804a462711e70b74c40b39193788e216), and extended-sRGB `RuntimeShader` color uniforms from [commit `e09a0cb`](https://github.com/Kyant0/AndroidLiquidGlass/commit/e09a0cb02de6d566c9de0070fcd3329d759ea005). Two pieces of that upstream change target Compose Multiplatform and are re-expressed in equivalent AndroidX Compose form instead of copied verbatim: `Paint.nativePaint` becomes `Paint.asFrameworkPaint()` (the Compose `nativePaint` property is module-internal and not visible to this library) and `Color.toColorLong()` becomes `Color.toArgb()` (`toColorLong` is absent from AndroidX Compose ui-graphics 1.7.8 and 1.8.2). This is a targeted source backport, not a full upstream source sync. The upstream AGP/Kotlin/Compose/Gradle toolchain upgrade is intentionally not imported because it would require a coordinated project-wide migration.

No separate GPL music-analysis library is embedded.
