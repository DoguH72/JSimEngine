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

## Optional later plans

- **Analog-to-digital conversion demo** to show how sample rate and quantization
  resolution affect a waveform.
- **Phase 7 stretch goal** to add a one-variable Kalman filter and plot the true
  signal, noisy measurements, and filter estimate together.
