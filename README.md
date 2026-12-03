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

## Blocks

| Block | What it does |
|---|---|
| Constant | Produces the same value every tick. |
| Sine Wave, Square Wave | Generate a sample at the current simulation time. |
| Adder, Multiplier, Gain | Combine or scale input signals. |
| Delay | Outputs the previous input sample, starting with its initial value. |
| Integrator | Updates a stored total using Forward Euler. |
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

- A first-order transfer function block for models expressed as `H(s)`.
- An analog-to-digital conversion demo for sampling and quantization.
- A one-variable Kalman filter for estimating a signal from noisy measurements.

## License

JSimEngine is available under the [MIT License](LICENSE).
