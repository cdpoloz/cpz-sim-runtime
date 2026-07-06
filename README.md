# CPZ SIM Runtime

![Java](https://img.shields.io/badge/Java-26+-orange)
![Status](https://img.shields.io/badge/status-active-brightgreen)
![License](https://img.shields.io/badge/license-Apache--2.0-lightgrey)
[![GitHub](https://img.shields.io/badge/GitHub-cdpoloz-181717?logo=github)](https://github.com/cdpoloz)

`cpz-sim-runtime` is the interactive execution layer for the CPZ simulation ecosystem.

It is designed to coordinate real-time playback for simulation backends such as:

- `cpz-sim-datacenter`
- `cpz-sim-sc2`

The runtime is intentionally domain-agnostic. It does not know what a datacenter or SC2 economy is. Its only responsibility is to control how a simulation engine advances over real time.

This library is intended to be published to Maven Central once the initial API stabilizes.

---

## Purpose

`cpz-sim-foundation` already provides the logical simulation model:

- `SimulationClock`
- `SimulationTick`
- `SimulationEngine`
- `Simulatable`

Domain libraries such as `cpz-sim-datacenter` and `cpz-sim-sc2` provide systems, domain entities, data sources, and snapshot providers.

Processing-based UI projects need one more layer: a reusable controller that decides when to advance the simulation while the UI is running.

That is the role of `cpz-sim-runtime`.

```text
Real time passes
→ runtime timer accumulates elapsed time
→ runtime decides whether one or more simulation ticks are due
→ SimulationEngine.step()
→ domain systems update
→ listeners receive the completed tick
→ UI reads snapshots and renders state
```

---

## Design goals

- Pure Java.
- No Processing dependency.
- No UI framework dependency.
- No domain-specific dependency.
- No JSON/Jackson dependency.
- No internal threads in the initial version.
- Deterministic backend execution.
- Reusable by all CPZ simulation backends.
- Suitable for interactive UIs, demos, and controlled simulation playback.

---

## Library relationships

```mermaid
flowchart TD
    Utils["cpz-utils<br/>TimeSource<br/>FixedStepTimer"]
    Foundation["cpz-sim-foundation<br/>SimulationClock<br/>SimulationTick<br/>SimulationEngine<br/>Simulatable"]
    Runtime["cpz-sim-runtime<br/>SimulationRuntime<br/>RuntimeOptions<br/>RuntimeState<br/>RuntimeTickListener"]

    Datacenter["cpz-sim-datacenter<br/>Datacenter<br/>Systems<br/>Snapshots"]
    Sc2["cpz-sim-sc2<br/>Future domain backend"]

    DatacenterUI["sim-datacenter-ui<br/>Processing UI"]
    Sc2UI["sim-sc2-ui<br/>Future UI"]

    Utils --> Runtime
    Foundation --> Runtime

    Foundation --> Datacenter
    Foundation --> Sc2

    Runtime --> DatacenterUI
    Runtime --> Sc2UI

    Datacenter --> DatacenterUI
    Sc2 --> Sc2UI
```

---

## Maven usage

When published to Maven Central, UI projects will consume `cpz-sim-runtime` as a normal Maven dependency.

```xml
<dependency>
    <groupId>com.cpz.sim</groupId>
    <artifactId>cpz-sim-runtime</artifactId>
    <version>0.1.0-alpha.1</version>
</dependency>
```

A Processing UI for the datacenter simulator would typically also depend on the datacenter backend:

```xml
<dependency>
    <groupId>com.cpz.sim</groupId>
    <artifactId>cpz-sim-datacenter</artifactId>
    <version>0.1.0-alpha.1</version>
</dependency>
```

If the UI imports foundation classes directly, declare `cpz-sim-foundation` explicitly too:

```xml
<dependency>
    <groupId>com.cpz.sim</groupId>
    <artifactId>cpz-sim-foundation</artifactId>
    <version>0.1.0-alpha.1</version>
</dependency>
```

Even if `cpz-sim-foundation` is pulled transitively through `cpz-sim-datacenter`, declaring it explicitly is recommended when the UI uses foundation classes directly.

---

## Local development workflow

Before `cpz-sim-runtime`, `cpz-sim-foundation`, and `cpz-sim-datacenter` are published publicly, developers can install them into their local Maven repository.

Recommended order:

```bash
cd cpz-sim-foundation
mvn clean install
```

```bash
cd cpz-sim-runtime
mvn clean install
```

```bash
cd cpz-sim-datacenter
mvn clean install
```

Then a UI project such as `sim-datacenter-ui` can resolve the dependencies from the local Maven repository.

For reproducible internal collaboration, use tagged alpha versions such as:

```text
v0.1.0-alpha.1
```

Avoid depending on mutable `SNAPSHOT` versions when sharing a stable cut with another developer.

---

## Core concept

There are two different notions of time:

```text
SimulationTick.deltaTime
= simulated time advanced per engine step

Runtime playback period
= real-world time between simulation steps
```

Example:

```text
Simulation time step: 30 minutes
Playback period: 200 milliseconds

Every 200 ms of real time
→ advance one simulation tick
→ the simulation moves forward by 30 simulated minutes
```

Changing the playback period makes the simulation appear faster or slower in the UI. It does not change the physical or logical simulation time represented by `SimulationTick.deltaTime`.

---

## Why FixedStepTimer?

The runtime should use `FixedStepTimer` from `cpz-utils`, not the simpler `Timer`.

A regular pulse timer is enough when only one pulse is needed after a period elapses. However, an interactive UI loop can be delayed by rendering, garbage collection, blocking operations, or window focus changes.

`FixedStepTimer` is a better fit because it:

- Accumulates elapsed real time.
- Converts elapsed real time into discrete fixed steps.
- Allows steps to be consumed explicitly.
- Preserves sub-step remainder.
- Can report multiple available steps if the UI was delayed.

This allows the runtime to advance the simulation reliably without silently losing elapsed real time.

To avoid long catch-up freezes, the runtime should also limit how many simulation steps may be executed during one UI frame.

---

## Preliminary API

The first version of `cpz-sim-runtime` is expected to expose a small API.

Package:

```java
package com.cpz.sim.runtime;
```

Expected classes:

```text
SimulationRuntime
RuntimeOptions
RuntimeState
RuntimeTickListener
```

### RuntimeState

```java
public enum RuntimeState {
    STOPPED,
    PAUSED,
    RUNNING
}
```

Suggested semantics:

```text
RUNNING
  The runtime timer is accumulating real time and update() may advance ticks.

PAUSED
  The runtime timer is stopped, but the simulation state is preserved.

STOPPED
  The runtime timer is reset and the SimulationEngine is reset.
```

### RuntimeOptions

```java
public record RuntimeOptions(
        int playbackPeriodMillis,
        int maxStepsPerUpdate
) {
}
```

Recommended initial values:

```java
new RuntimeOptions(200, 5)
```

Meaning:

```text
playbackPeriodMillis = 200
  Try to advance one simulation tick every 200 ms of real time.

maxStepsPerUpdate = 5
  Never execute more than 5 engine steps during a single runtime.update() call.
```

### RuntimeTickListener

```java
@FunctionalInterface
public interface RuntimeTickListener {

    void onTickCompleted(SimulationTick tick);
}
```

Tick listeners allow domain-specific UI code to capture snapshots, update charts, write logs, or trigger visual effects without making `cpz-sim-runtime` depend on a specific simulator.

### SimulationRuntime

Expected methods:

```java
public final class SimulationRuntime {

    public void play();

    public void pause();

    public void stop();

    public SimulationTick stepOnce();

    public int update();

    public void setPlaybackPeriodMillis(int playbackPeriodMillis);

    public void setMaxStepsPerUpdate(int maxStepsPerUpdate);

    public void addTickListener(RuntimeTickListener listener);

    public void removeTickListener(RuntimeTickListener listener);

    public RuntimeState getState();

    public SimulationTick currentTick();

    public long getPlaybackPeriodMillis();

    public int getMaxStepsPerUpdate();
}
```

---

## Runtime execution flow

```mermaid
sequenceDiagram
    participant Processing as Processing draw()
    participant Runtime as SimulationRuntime
    participant Timer as FixedStepTimer
    participant Engine as SimulationEngine
    participant Systems as Domain systems
    participant Listener as RuntimeTickListener
    participant UI as UI state / snapshots

    Processing->>Runtime: update()
    Runtime->>Timer: pollStep()

    alt no fixed step available
        Runtime-->>Processing: 0 executed steps
    else one or more steps available
        loop up to maxStepsPerUpdate
            Runtime->>Engine: step()
            Engine->>Systems: update(tick)
            Engine-->>Runtime: SimulationTick
            Runtime->>Listener: onTickCompleted(tick)
            Listener->>UI: capture/update snapshot
        end
        Runtime-->>Processing: executed step count
    end
```

---

## Processing usage

A Processing UI should not control simulation systems directly from `draw()`.

Instead, it should call `runtime.update()` once per frame. The runtime decides whether enough real time has elapsed to advance the simulation.

### Example setup

```java
import com.cpz.sim.foundation.engine.SimulationEngine;
import com.cpz.sim.foundation.time.SimulationClock;
import com.cpz.sim.runtime.RuntimeOptions;
import com.cpz.sim.runtime.SimulationRuntime;

import java.time.Duration;

public class DatacenterSketch extends PApplet {

    private SimulationRuntime runtime;
    private EnergyConsumptionSnapshot currentEnergySnapshot;

    @Override
    public void settings() {
        size(1280, 720);
    }

    @Override
    public void setup() {
        SimulationClock clock = new SimulationClock(Duration.ofMinutes(30));
        SimulationEngine engine = new SimulationEngine(clock);

        // Domain systems come from cpz-sim-datacenter.
        engine.register(workloadSystem);
        engine.register(powerConsumptionSystem);
        engine.register(temperatureSystem);
        engine.register(energyConsumptionSystem);

        runtime = new SimulationRuntime(
                engine,
                new RuntimeOptions(200, 5)
        );

        runtime.addTickListener(tick -> {
            currentEnergySnapshot = energySnapshotProvider.capture(tick);
        });

        runtime.play();
    }

    @Override
    public void draw() {
        background(0);

        runtime.update();

        if (currentEnergySnapshot != null) {
            renderDatacenter(currentEnergySnapshot);
        }

        renderControls();
    }
}
```

The UI renders the most recent snapshot. It does not need to know whether a tick was completed during the current frame.

---

## UI controls

Typical Processing controls can call the runtime directly:

```java
void onPlayButtonClicked() {
    runtime.play();
}

void onPauseButtonClicked() {
    runtime.pause();
}

void onStopButtonClicked() {
    runtime.stop();
}

void onStepButtonClicked() {
    runtime.stepOnce();
}

void onSpeedSliderChanged(int playbackPeriodMillis) {
    runtime.setPlaybackPeriodMillis(playbackPeriodMillis);
}
```

A smaller `playbackPeriodMillis` means faster playback.

A larger `playbackPeriodMillis` means slower playback.

This only affects real-time playback speed. It does not change the simulated duration of each tick.

---

## Datacenter UI example

For `sim-datacenter-ui`, the UI may depend on:

```text
cpz-utils
cpz-sim-foundation
cpz-sim-runtime
cpz-sim-datacenter
cpz-mvvm-processing-controls
Processing core
```

A typical flow is:

```text
Load or build datacenter configuration
→ create SimulationClock
→ create SimulationEngine
→ register datacenter systems in causal order
→ create EnergyConsumptionSnapshotProvider
→ create SimulationRuntime
→ attach RuntimeTickListener
→ call runtime.update() from draw()
→ render latest snapshot
```

Current recommended datacenter system order:

```text
WorkloadSystem
→ PowerConsumptionSystem
→ TemperatureSystem
→ EnergyConsumptionSystem
→ Snapshot providers/listeners
```

`TemperatureSystem` is planned as the next natural milestone. Until it exists, the current order may be:

```text
WorkloadSystem
→ PowerConsumptionSystem
→ EnergyConsumptionSystem
→ Snapshot providers/listeners
```

---

## Snapshot handling

`cpz-sim-runtime` should not define domain snapshots.

A datacenter UI should capture datacenter snapshots from a runtime listener:

```java
runtime.addTickListener(tick -> {
    currentEnergySnapshot = energySnapshotProvider.capture(tick);
});
```

An SC2 UI may capture snapshots:

```java
runtime.addTickListener(tick -> {
currentEconomySnapshot = economySnapshotProvider.capture(tick);
});
```

The pattern is shared, but the snapshot type remains domain-specific.

---

## Threading model

The initial runtime is single-threaded.

It does not create a background thread.

The UI owns the application loop and calls:

```java
runtime.update();
```

This design works well with Processing because Processing already provides a rendering loop through `draw()`.

Advantages:

- Easier debugging.
- Deterministic execution order.
- No synchronization required for UI state.
- No race conditions between simulation and rendering.
- Compatible with Processing's single-threaded drawing model.

A future runtime module may provide threaded execution, but that should be separate from the initial API.

---

## Error handling policy

The initial runtime should fail fast for invalid configuration:

```text
playbackPeriodMillis <= 0
  throw IllegalArgumentException

maxStepsPerUpdate <= 0
  throw IllegalArgumentException

null SimulationEngine
  throw NullPointerException or IllegalArgumentException

manual step while RUNNING
  throw IllegalStateException
```

The first version should avoid swallowing exceptions from domain systems. If a registered system fails during `engine.step()`, the exception should surface to the caller. UI projects can decide whether to pause the runtime, show an error dialog, or stop the simulation.

---

## Testing recommendations

The runtime should be tested with an injectable `TimeSource` from `cpz-utils`.

Recommended tests:

```text
play starts timer and enters RUNNING
pause stops timer and preserves simulation state
stop resets timer and engine
stepOnce advances exactly one tick while paused/stopped
stepOnce is rejected while running
update does nothing while paused
update advances one tick when one fixed step is available
update advances multiple ticks when multiple fixed steps are available
update respects maxStepsPerUpdate
setPlaybackPeriodMillis changes playback speed
tick listeners are called after each completed step
removed listeners are not called
```

Using an injectable `TimeSource` avoids sleeping in tests and keeps the test suite deterministic.

---

## Versioning

Initial internal/preliminary release:

```text
0.1.0-alpha.1
```

Recommended meaning:

```text
alpha
  API is usable but still allowed to change.

SNAPSHOT
  Mutable development version. Avoid using it for reproducible collaboration.

alpha.1
  Fixed internal cut. Suitable for another developer to clone, install locally, and build against.
```

---

## Non-goals for 0.1.0-alpha.1

`cpz-sim-runtime` should not include:

- Datacenter-specific logic.
- SC2-specific logic.
- Logic from unrelated future simulation domains.
- Processing classes.
- UI widgets.
- JSON configuration loading.
- Snapshot models.
- Charting.
- CSV export.
- Background threading.
- Network or client/server execution.

These features belong either to domain backends, UI projects, or future specialized runtime modules.

---

## Summary

`cpz-sim-runtime` is the common playback controller for the CPZ simulation ecosystem.

It bridges:

```text
real-world UI time
```

and:

```text
logical simulation ticks
```

It should remain small, pure, deterministic, and domain-agnostic.

Processing UIs should call `runtime.update()` from `draw()`, use UI controls to call `play()`, `pause()`, `stop()`, `stepOnce()`, and `setPlaybackPeriodMillis(...)`, and capture domain-specific snapshots through `RuntimeTickListener`.

---

## License

`cpz-sim-runtime` is released under the Apache License, Version 2.0. See [LICENSE](LICENSE).

---

## Author

**Carlos Polo Zamora**  
GitHub: https://github.com/cdpoloz  
Alias: CPZ / cepezeta / cdpoloz
