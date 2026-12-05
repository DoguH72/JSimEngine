# JSimEngine

JSimEngine is a Simulink-inspired Java app for building and running discrete-time
signal models. Connect blocks on a Swing canvas, inspect their port values, and
compare the waveform and frequency spectrum on a Scope.

## Run JSimEngine

### Portable Windows build

If you have `JSimEngine-Windows-x64.zip`, extract the whole archive, open the
`JSimEngine` folder, and double-click `JSimEngine.exe`. The package includes Java.
Keep the `app` and `runtime` folders beside the launcher.

### Build from source

You’ll need JDK 17 or newer and Maven. Use the folder containing
[pom.xml](pom.xml) to build the app and launch the resulting JAR.

```text
mvn package
java -jar target/JSimEngine-1.0-SNAPSHOT-app.jar
```

`mvn package` runs the tests and produces the desktop JAR with its dependencies.
You can run just the tests with `mvn test`.

## Try your first graph

The workbench opens with this graph ready to run.

```text
[Sine Wave, 25 Hz] ──▶ [Gain ×2] ──▶ [Scope]
```

Click **Step** twice. The Scope plots `0` at `0.00 s` and `2` at `0.01 s`.
Click **Run** to collect samples continuously or **Pause** to inspect the result.
While paused, select the Gain block and change its multiplier to see how it
changes the amplitude.

To build your own graph, choose **New graph**, add blocks from the palette, and
drag them into place. Drag a blue output port to a teal input port to connect
them. To move a wire, pick it up by its connected input and drop it on a free
input. Drop it on empty canvas or right-click the input to disconnect it.
Select a block to see its latest port values, or select a Scope to see its
waveform.

Use **−** and **+** above the graph to zoom from 25% to 200%, or **Fit** to
bring the graph into view. Click the percentage to return to 100% zoom.

## View a signal's spectrum

While paused, select a Sine Wave or Square Wave block to edit its frequency.
You can change a sine wave's amplitude or a square wave's high and low levels.
The square wave spends half of each cycle at each level.

Select a connected Scope and open the **Spectrum** tab. **Run** collects
samples for the FFT. The example's `25 Hz` sine and gain of `2` produce a
peak at `25 Hz` with amplitude `2`.

The spectrum uses the latest power-of-two window of up to 512 Scope samples.
The tab shows the sample rate and the spacing between frequency bins. A tone
between bins can spread across neighboring bins. Use **Clear samples** while
paused to start a fresh measurement after an edit.

## Try sampling and quantization

Choose **Load example → Sampling and quantization**. A `75 Hz` sine feeds
an unquantized Scope and a second Scope through a Quantizer.

1. Select the upper Scope, open **Spectrum**, and run the graph. At the
   default `100 Hz` sample rate, the peak appears at `25 Hz`.
2. Pause, enter `200` in **Sample rate (Hz)** at the bottom of the window, and
   click **Apply rate**. The graph starts at tick zero with its current
   blocks and settings. After running again, the peak appears at `75 Hz`.
   A rate change resets Scope captures and restores each block's initial state.
3. Select the lower Scope and open **Waveform**. The demo's 2-bit Quantizer
   leaves four possible sample values between `−1` and `+1`. Pause and
   change its bit depth to `8`, apply the settings, and use **Clear samples**
   to capture the finer result.

New Quantizers default to 8 bits and accept 1 through 16 bits. They round to
the nearest of `2^bits` equally spaced levels, including both endpoints.
Midpoint ties round up. Values outside the range clip to the nearest endpoint.

## Compare FIR and IIR filters

Choose **Load example → FIR and IIR impulse responses**, then press **Step**
four times. The upper Scope shows the two-sample moving average
`0.5, 0.5, 0, 0`. The lower Scope shows the recursive response
`0.5, 0.25, 0.125, 0.0625`.

Select a filter and enter comma- or space-separated coefficients in the
inspector. Numerator coefficients `b[0], b[1], …` multiply the current and
previous inputs. An IIR filter subtracts the denominator terms
`a[1] × y[n-1], a[2] × y[n-2], …` and divides the result by `a[0]`.
For example, `b = 0.5` and `a = 1, -0.5` give
`y[n] = 0.5 × x[n] + 0.5 × y[n-1]`.

Applying new coefficients clears that filter's history. Use **Restart run**
to replay the impulse from tick zero with the edited settings.
Change the IIR denominator from `1, -0.5` to `1, -0.8` to see a slower decay.

## Check a convolution sample by sample

Choose **Load example → Sequence and convolution** and open the **Samples**
tab. Press **Step** six times. The source sends `1, 0, -1, 2` and then sends
zeros. The two-sample moving-average FIR produces
`0.5, 0.5, -0.5, 0.5, 1, 0`. At tick 4 the current input is zero and
the previous input is `2`, so the filter returns `1`.

The table gives each Scope its own column and aligns values by tick. A blank
cell means the Scope has no captured value for that tick. A zero is a
recorded measurement. The table shows the latest 512 captured ticks.

Select the Sequence block to enter another list of comma- or space-separated
values. Click **Apply sequence**, then **Restart run** to start with the first
value again. Saving the graph preserves the entered sequence.

## Inspect a filter's frequency response

Choose **Load example → 50 Hz notch filter**, select the FIR block, and open
**Filter analysis**. The tab evaluates the entered coefficients from zero
to the Nyquist frequency and shows gain in decibels and phase in degrees.
It updates when you change the coefficients or sample rate.

At the example's `400 Hz` sample rate, `50 Hz` is one eighth of a cycle
per sample. The numerator `1, -1.4142135623730951, 1` places two zeros
at angles of plus and minus `π/4` on the unit circle. The gain plot has a
notch at `50 Hz`. Step the example and compare the two Scope traces
to see the tone disappear after the two startup samples.

The pole-zero plot displays roots of the entered polynomials before any
pole-zero cancellation. Click a marker or **Root values** to read and copy
its computed real and imaginary parts, radius, and angle. The list shows
the count for repeated roots at the same coordinate, such as a double pole
at the origin. The numerical root plot supports effective polynomial
degrees up to 32.

## See how filters change noise

Choose **Load example → Gaussian noise and filtering** and click **Fit** to
see all three Scopes. Open **Statistics** and press **Run**. Pause after a
few hundred samples and click each Scope to compare its measurements.
Hover over the autocorrelation plot to read the coefficient and covariance
at each lag.

| Scope | Theoretical variance | Theoretical lag-1 correlation | Power spectrum |
|---|---:|---:|---|
| Unfiltered | 1 | 0 | Flat |
| Averaged, taps `0.5, 0.5` | 0.5 | +0.5 | Stronger at low frequencies |
| Differenced, taps `0.5, -0.5` | 0.5 | -0.5 | Stronger at high frequencies |

These are steady-state predictions for zero-mean white noise with unit
variance. The tab estimates the mean, variance, and autocorrelation from
the latest 512 Scope samples. The variance uses the capture's mean and
divides by the number of captured samples. Autocorrelation uses that same
denominator for its covariance estimates and then divides by the estimated
variance. It is undefined for a constant capture.

The one-sided power spectral density (PSD) shows power per hertz from zero
to Nyquist after subtracting the capture's mean. It averages Hann-windowed
64-sample segments with 50% overlap. Finite captures give different
estimates for different seeds. **Restart run** replays the same sequence
for a fixed seed. Select Gaussian Noise to edit its seed, mean, or standard
deviation, then use **Apply and restart** for a fresh capture. For example,
a standard deviation of `2` gives a theoretical variance of `4`.

## Blocks

| Block | What it does |
|---|---|
| Constant | Produces the same value every tick. |
| Sine Wave, Square Wave | Generate a sample at the current simulation time. |
| Step | Switches from zero to a configurable amplitude at the first sample on or after the start time. |
| Impulse | Emits a configurable amplitude at tick zero and zero every tick after that. |
| Sequence | Emits one value from an editable list per tick starting at tick zero, then emits zeros. |
| Gaussian Noise | Emits seeded Gaussian samples with an editable mean and standard deviation. |
| Adder, Multiplier, Gain | Combine or scale input signals. |
| Quantizer | Rounds each sample to an adjustable set of levels within a chosen range. |
| FIR Filter | Combines the current input and previous input samples using the numerator coefficients. |
| IIR Filter | Uses numerator and denominator coefficients to combine input samples and previous outputs. |
| Delay | Outputs the previous input sample, starting with its initial value. |
| Integrator | Updates a stored total using Forward Euler. |
| Transfer Function | Simulates a first-order system with editable DC gain and time constant using Forward Euler. |
| Scope | Displays samples from a connected signal over time. |

### Example · RC low-pass filter

This feedback graph models how a capacitor voltage responds to a square wave
that switches between `+1 V` and `−1 V`.

```text
Square Wave ──▶ Adder.inA
Adder.sum ──▶ Gain(×50) ──▶ Integrator ──▶ Scope
Integrator ──▶ Gain(×−1) ──▶ Adder.inB
```

With the default `0.01 s` step, the Integrator moves its voltage halfway toward
the input each tick. The Scope should show `0`, `0.50`, `0.75`, and `−0.125`
over the first four ticks.

### Compare two RC step responses

While paused, choose **Load example → RC step response**.
The Step drives both the first-order block and the wired feedback circuit.
Press **Step** four times, then select each Scope to compare the samples.
Both start at zero and give `0`, `0.5`, `0.75`, and `0.875`.

The Transfer Function block models `H(s) = K / (1 + τs)`, where `K` is the DC
gain and `τ` is the time constant in seconds. With the default `K = 1`,
`τ = 0.02 s`, and a `0.01 s` simulation step, Forward Euler moves the output
halfway toward the input on every tick.

Try a fresh `Impulse → Transfer Function → Scope` graph to see the response to
a single sample. With the default settings the first four outputs are
`0`, `0.5`, `0.25`, and `0.125`. Save and reopen the graph to replay from tick
zero. The default impulse has sample height one.

## Save and reopen a graph

Pause the simulation and use **Save JSON** to store the blocks, their settings
and positions, the named wire connections, and the step size. **Open JSON**
recreates the diagram and starts it at tick zero with the saved initial values.
If a file fails validation, the workbench keeps the current diagram available.

## How it works

The engine builds on `AbstractBlock`, typed input and output ports, and
`Wire<T>`. `ExecutionGraph` uses Kahn’s algorithm to find which blocks can
evaluate with the inputs available on each tick. Delay and Integrator blocks
publish stored values, which lets them participate in feedback loops. A loop
that needs every block’s output on the same tick is rejected.

By default, `graph.step()` runs serially. Java callers can pass an
`ExecutorService` to `graph.step(workers)` to run independent blocks in parallel.
The graph delivers each batch’s outputs before the next batch starts, then
updates block memory and advances the clock. The default step is `0.01 s`, and
Java callers can set another fixed interval through the graph constructor.

The workbench follows **Model–View–Controller**. The model manages the graph and
recorded samples, the controller handles actions and playback, and Swing draws
the canvas and the Scope.

| Directory | Contents |
|---|---|
| [Engine](src/main/java/engine) | Blocks, ports, wires, the simulation clock, and execution scheduling |
| [Workbench](src/main/java/workbench) | Swing editor, playback, plotting, and JSON persistence |
| [Console examples](src/main/java/examples) | Waveform, feedback, integration, and parallel execution demos |
| [Tests](src/test/java) | Engine, clock, workbench, and JSON round-trip tests |

## Planned experiments

- A one-variable Kalman filter for estimating a signal from noisy measurements.

## License

JSimEngine is available under the [MIT License](LICENSE).
