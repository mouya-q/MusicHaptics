# Haptic expression (6.4.2)

This note describes how event weight is mapped to the available actuator controls.

## Event model

The renderer separates transient impacts from continuous texture. Event class sets the
initial weight; device capability and the remaining timing budget constrain the output.

- **Timing:** schedule the event against the estimated audible time.
- **Band:** bass, percussion, vocals and sustained energy use separate event classes.
- **Output:** use amplitude, primitives or pulse duration according to reported capability.

## Output selection

The output is chosen from what the device reports, not from its name:

| Output | Typical devices | How weight is expressed |
| --- | --- | --- |
| Root direct drive (gain, duration) | AW8697-class LRAs, with the root service | real amplitude and duration (tuning is the next phase) |
| Amplitude envelope | most phones with amplitude control | amplitude levels, `Light/Heavy contrast`, and a soft rumble tail on heavy kicks (Taptic style) |
| Primitive composition | phones with primitives but no amplitude control | TICK / CLICK / THUD chosen by weight class, scaled inside the class |
| Default amplitude only | HAL-owned amplitude (for example Xiaomi 10) | pulse patterns: how long, and how many pulses |
| Neither amplitude nor primitives | older and budget phones | the same pulse patterns |

## Pulse patterns (outputs that cannot take an amplitude)

Amplitude is out of reach, so a hit is made of **duration and pulse count**:

- light: one short, crisp pulse
- medium: one firmer pulse
- heavy: a long pulse, a small gap, a short echo (reads as weight; a heavy kick and a
  heavy snare use different lengths)

Pulse lengths are scaled by the configured actuator rise and fall
time (`ActuatorProfile`): a slow ERM-class motor gets longer pulses and wider gaps than a
fast X-axis LRA, a pulse is never shorter than the rise time (it would not develop), the gap
always outlasts the fall time (or two pulses merge into one), and the whole pattern is fitted
into the time left before the next onset. If it does not fit, the echo is dropped first.

## Restraint (Taptic style)

The Xiaomi 10 trace showed that many short Taptic hits were
5 to 8 ms vocal and body ticks at intensity 0.1 to 0.2, which are below what a small LRA can
make felt and made the output feel messy. The style now leaves things out:

- kick and snare are the rhythmic backbone and only need to clear a low bar
  (0.14 and 0.16 intensity);
- vocal and body energy are texture: they play only when strong (0.30) and only after
  260 ms without a kick or snare, so they fill gaps instead of competing with the beat;
- no pulse is shorter than 8 ms, the shortest a hand can feel on a small LRA;
- a dropped event does not consume the cooldown slot.

## Settings

- **Style: Taptic (拟真)**: turns the pulse patterns on for the outputs above, and the
  rumble tail for amplitude-capable outputs. Other styles are unchanged.
- **Light/heavy contrast** (0.5 to 2.0, default 1.0): above 1 soft hits get softer and hard
  hits harder; 1.0 changes nothing. Works with every style and output that reads intensity.

## Not implemented

- Continuous bass: a sustained low-frequency texture that follows the sub-band envelope. It
  needs a continuous amplitude control, so it belongs to root direct drive (and to
  amplitude-capable devices once the root path is proven stable); it is not simulated with
  fast repeated waveforms, which Android replaces on every call.
- Direct-drive envelopes: with a real gain control the same weight classes should be played
  as amplitude, not only as duration.
- A per-device calibration screen that lets the user fit the pattern lengths to their motor.

## Not verified

The pattern lengths and class boundaries are a first design, not measured on hardware. The
unit tests (`HapticExpressionTest`) cover the rules (budget, rise/fall floors, class
boundaries, contrast) and run in CI; the feel has to be judged on a device, which is why the
style is opt-in and the contrast slider exists.
