<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" alt="MusicHapticsX" width="120">
</p>

<h1 align="center">MusicHapticsX</h1>

<p align="center">
  <a href="https://www.android.com/">Android</a> ·
  <a href="https://github.com/LSPosed/LSPosed">LSPosed</a> ·
  <a href="https://github.com/mouya-q/MusicHaptics/actions">Build</a> ·
  <a href="LICENSE">MIT License</a>
</p>

<p align="center">[简体中文] | <a href="README_EN.md">English</a></p>

MusicHapticsX 是 Android 音乐触觉模块。模块从播放器获取 PCM 音频，分析节奏与瞬态，再根据设备振动器的输出能力生成触觉事件。

本项目独立维护，与 Xiaomi、HyperOS、Apple、LSPosed 及音乐服务提供商无官方关联。

## 功能

- 通过 LSPosed Hook 常见的 `AudioTrack.write()` 路径，优先使用播放器 PCM。
- 使用 Rust DSP 分析频段、瞬态、谱流量和节奏；C++ 层负责 JNI 与触觉输出。
- 将音频事件分为 `KICK`、`SNARE`、`VOCAL` 和 `BODY`，分别设置强度和时长。
- 使用 `AudioTrack.getTimestamp()` 估算可听时间，按播放时钟调度触觉。
- 根据设备档案调整增益、冷却时间、持续时间和输出方式。
- 支持 Android Vibrator、振动原语、波形和可用设备上的 Root 直驱。
- 直接读取 LSPosed 作用域，不维护单独的应用白名单。
- 支持全局、应用和进程三级参数；进程配置覆盖应用配置，未设置的参数向上继承。
- 提供 Phira 谱面触觉适配器。当前播放时钟基于 Android 播放状态估算。

## 工作流程

```text
LSPosed Hook
    │
    ▼
AudioTrack PCM
    │
    ▼
AudioIngress
    │
    ▼
Rust DSP / C++ fallback
    │
    ▼
Semantic Events
    │
    ▼
HapticEngine
    │
    ├── Root direct drive
    └── Android Vibrator
```

音频 Hook 只复制必要数据并提交到工作线程。DSP 和触觉调度不在播放器的音频写线程中执行。

## 安装

**要求**

- Android 9.0（API 28）或更新版本
- ARM64 设备
- LSPosed 或兼容 Xposed API 82+ 的框架
- 已 Root 并安装 LSPosed 或兼容框架；Root 直驱是可选输出路径

**步骤**

1. 安装 MusicHapticsX APK。
2. 在 LSPosed 中启用模块。
3. 将需要处理的播放器加入 MusicHapticsX 的 LSPosed 作用域。
4. 打开模块设置，确认读取到的应用列表与 LSPosed 中的勾选项一致。
5. 根据需要设置全局参数、应用参数或单独的进程参数。
6. 强行停止目标播放器并重新打开。

## 参数优先级

```text
全局设置
   ↓
应用设置
   ↓
进程设置
```

进程级参数优先级最高。未填写的参数继承应用设置；应用级未填写的参数继承全局设置。

进程选择器根据应用清单中的 application、activity、service、receiver 和 provider 声明生成。运行时动态创建且未在清单中声明的进程不会出现在列表中。

## Phira

Phira 适配器识别官方包名 `org.flos.phira` 及名称中包含 `phira` 的改包版本，从当前应用私有目录读取谱面，并根据 Android 播放状态推进谱面时钟。

Phira 的音频路径使用 Rust/Oboe。Android 公共播放回调不提供 Oboe 的精确媒体位置，因此当前时钟可处理播放与暂停，但任意 Seek 和变速播放仍可能产生偏差。该适配器尚需在实际设备上验证。

## 构建

需要 JDK 17、Android SDK Platform 35、NDK `27.0.12077973`、CMake `3.22.1` 和 Gradle Wrapper。

```bash
./gradlew assembleDebug
./gradlew assembleRelease
python3 scripts/repo_check.py
```

APK 输出目录：`app/build/outputs/apk/`。

当前 Native ABI：`arm64-v8a`。

## 设备与限制

设备档案中的振动器参数用于初始调校，不等同于厂商公布的实测数据。不同 ROM、驱动和马达的输出差异需要逐机验证。

振动能力不足或 Root 直驱不可用时，模块使用 Android Vibrator 回退路径。Phira 的 Seek 和非 1.0 倍速同步尚未接入原生 Oboe 流位置。

## 许可

项目采用 MIT License。LiquidGlass 相关代码及其他第三方组件的许可见仓库内对应文件。
