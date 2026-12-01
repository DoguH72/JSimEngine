# JSimEngine
Simulink inspired Java engine for discrete signal simulation

## Phase 3 demo

Run the tests and print the sample tables from the project directory.

```text
mvn test
java -cp target/classes examples.Phase3Demo
```

The demo shows a sine wave and its amplified output, a square wave, a counter built
with delayed feedback, and a constant flow rate integrated into a total.

The graph evaluates its first tick at `0.00 s` and advances after each successful
step. `new ExecutionGraph()` uses a `0.01 s` step, and `new ExecutionGraph(stepSizeSeconds)`
selects a different fixed interval. Read the graph's time before stepping to label
the outputs from that step.

## Phase 4 demo

After running `mvn test`, print the execution batches and compare the parallel
and serial outputs of a graph with two independent branches.

```text
java -cp target/classes examples.Phase4Demo
```

`graph.step()` runs a tick serially. Pass an `ExecutorService` to
`graph.step(workers)` to parallelize batches of ready blocks. Each batch
finishes before its wires deliver values to the next batch. Both modes use
the same simulation clock and save block memory at the end of the tick.

The caller owns the worker pool and can reuse it across ticks. Call
`step(workers)` from outside the pool, and keep graph and port edits between
ticks. Blocks running in parallel should treat shared input values as read-only.

## Phase 5 Swing workbench

Run the tests and open the desktop window from the project directory.

```text
mvn test
java -cp target/classes workbench.SwingWorkbench
```

The window opens with `Sine Wave → Gain → Scope`. Click **Step** twice to
plot `0` at `0.00 s` and `2` at `0.01 s`. Use **Run** and **Pause** for continuous
playback. Select the gain block while paused to change its multiplier.

Use **New graph** to start with an empty canvas. Add blocks from the palette,
drag them into place, and drag an output port to an input port to connect them.
Right-click a connected input to remove its wire. Select a Scope to display
its most recent samples.

## Optional later plans

- **Analog-to-digital conversion demo** to show how sample rate and quantization
  resolution affect a waveform.
- **Phase 7 stretch goal** to add a one-variable Kalman filter and plot the true
  signal, noisy measurements, and filter estimate together.
