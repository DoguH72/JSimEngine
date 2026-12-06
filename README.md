# JSimEngine

JSimEngine is a small Simulink-inspired app, mainly about Signal analysis & processing. You connect various blocks to create or change a signal, then recieve the results and analysis as a graph or a table of samples.

## How I built it?

My primary job was to design the architecture & object models, such as blocks, wires and ports fitting together. Also used my course lectures and exams as reference to add spectrum, analysis graph etc down below. My secondary job was to do behavioral check. 

Codex helped me implement the Java engine part, Java Swing UI and also corrected few of my object flaws. An example could be me forgetting to import Apache Commons Math3 library while trying to calculate poles. Also codex helped me implement the JUnit tests, reviewed by GitHub copilot and me.

GitHub Copilot was the main edge case reviewer as i have refined it as an agent for this project. 


## Open the app

### Windows x64

Download `JSimEngine-Windows-x64.zip` from "Assets" on the
[Releases page](https://github.com/DoguH72/JSimEngine/releases). Extract the
whole ZIP, open the `JSimEngine` folder, and double-click `JSimEngine.exe`.
The download includes Java. Keep the `app` and `runtime` folders beside the
launcher.

### Build from source

You'll need Git, JDK 17 or newer, and Maven.

```text
git clone https://github.com/DoguH72/JSimEngine.git
cd JSimEngine
mvn package
java -jar target/JSimEngine-1.0-SNAPSHOT-app.jar
```

`mvn package` runs the tests and builds the app. Use `mvn test` to run the tests
on their own.

## Try it first

The app opens with a wave connected to a Gain block and a Scope.

```text
Sine Wave → Gain → Scope
```

Click "**Run**" and watch the wave on the Scope. Pause, select "**Gain**", change
its multiplier from 2 to 3, then click "**Apply**". Use "**Clear samples**" and
run again to see the bigger wave.

## Experiments to try

Use **Load example** to open these built-in graphs.

| Example | What to look for |
|---|---|
| **Sampling and quantization** | On the upper Scope, a 75 Hz wave shows up at 25 Hz in "**Spectrum**" when sampling at 100 Hz. Pause, set the rate to 200 Hz, click "**Apply rate**", and run again to see the peak at 75 Hz. |
| **Sequence and convolution** | Open "**Samples**" and press "**Step**" to compare the input and output one number at a time. |
| **FIR and IIR impulse responses** | Give two filters the same single pulse and see how long each output lasts. |
| **50 Hz notch filter** | Select the FIR block and open "**Filter analysis**" to see how it removes the 50 Hz wave. Click a circle or a × to read the values of a zero or pole. |
| **Gaussian noise and filtering** | Click "**Fit**", run for a few hundred samples, then select each Scope in "**Statistics**" to compare the original noise with the two filtered versions. |
| **RC step response** | Press "**Step**" four times and compare two ways to build the same filter. Both Scopes should show 0, 0.5, 0.75, 0.875. |

If you want to experiment yourself , choose "**New graph**", add blocks from the palette, and drag from a blue output port to a green input port. Drag the input end of an existing wire to move it, or drop it on empty space to unplug it.
"**Save JSON**" stores the diagram and its settings. "**Open JSON**" loads it
again at the start of the simulation.

## A quick guide to the Java code

- **Engine**. Each block extends `AbstractBlock`. Typed ports and wires
  carry values between blocks. `ExecutionGraph` uses the connections to order
  the work on each simulation step. [Engine code](src/main/java/engine)
- **Workbench**. The Swing view draws the app, the controller handles
  clicks and playback, and the model holds the graph and its captured
  samples. [Workbench code](src/main/java/workbench)
- **Tests**. JUnit checks behavior such as filter outputs, repeatable noise,
  and saving and opening a graph. [Tests](src/test/java)

One experiment I'd like to add later is a simple Kalman filter for estimating
a signal from noisy measurements, but i think we have some time until that.

## License

[MIT License](LICENSE)
