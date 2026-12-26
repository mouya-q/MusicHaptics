# Third-party notices

- AndroidX and Jetpack Compose: Apache License 2.0.
- Kotlin and kotlinx.coroutines: Apache License 2.0.
- libxposed interfaces: see the license files bundled with the AARs.
- LiquidGlass/backdrop: Apache License 2.0; see `liquidglass/LICENSE-APACHE-2.0`.

The LiquidGlass source includes selected fixes from
[AndroidLiquidGlass 2.0.2](https://github.com/Kyant0/AndroidLiquidGlass/tree/2.0.2):

- [`3d5e0b8`](https://github.com/Kyant0/AndroidLiquidGlass/commit/3d5e0b8bf5e91201d8c1beef8a71249d4606efec): per-corner refraction coordinates.
- [`6390ff5`](https://github.com/Kyant0/AndroidLiquidGlass/commit/6390ff5b804a462711e70b74c40b39193788e216): paint accessor update.
- [`e09a0cb`](https://github.com/Kyant0/AndroidLiquidGlass/commit/e09a0cb02de6d566c9de0070fcd3329d759ea005): extended-sRGB RuntimeShader uniforms.

The Compose Multiplatform calls in those changes are mapped to AndroidX Compose
APIs: `Paint.nativePaint` to `Paint.asFrameworkPaint()`, and
`Color.toColorLong()` to `Color.toArgb()`. The upstream toolchain upgrade is
not included.

No separate GPL music-analysis library is bundled.
