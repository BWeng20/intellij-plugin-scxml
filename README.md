## SCXML Sdk

IntelliJ Plugin for modeling, execution and debugging of Harel Statecharts via _State Chart XML (SCXML)_.

Harel Statecharts are an extended form of Finite-State Machines (FSM). Harel Statecharts are part of Unified Modeling Language (UML).

[SCXML](https://www.w3.org/TR/scxml/) is not only a XML Schema, it specifies also a generic state-machine-based execution environment with an implementation in pseudocode.

The plugin works together with two implementations of this pseudocode:
+ [javaFSM](https://github.com/BWeng20/javaFSM), a Java library. Its document model, graphical editor and trace client are used by this plugin.
+ [ruFSM](https://github.com/BWeng20/rFSM), written in Rust.

The plugin needs an IDE of JetBrains, version 2026.3 or newer.

### Features

![Screenshot.png](doc/Screenshot.png)

#### Editor

`.scxml` files are shown as text and diagram, side by side. Both show the same document: changes of the diagram are written to the text and can be
undone as usual, changes of the text are shown by the diagram. As long as the text has errors, the last correct diagram is shown and can't be changed.

If the cursor of the text is moved, the diagram shows and selects the state or transition at this position. If a state or transition is selected in the
diagram, the cursor moves to its start.

The text is validated by the XML Schema of SCXML. Additional problems are shown as errors if they prevent the start, e.g. unknown targets, otherwise
as warnings.

The layout is stored in the SCXML file, in elements and attributes of an own namespace. They are ignored by the runtimes.

#### Run and Debug

The context menu of a SCXML file contains _Run_ and _Debug_ for javaFSM and ruFSM. The run configurations (type _SCXML State Machine_) can also be
created manually. The runtime is an own process, it is stopped by the _Stop_ button of the IDE.

|               | Run                                 | Debug                                                                        |
|---------------|-------------------------------------|------------------------------------------------------------------------------|
| Start         | The runtime starts the file         | The runtime starts empty, the file is uploaded by the trace window           |
| End           | Together with the state machine     | Only by _Stop_, so changed versions of the file can be tested without restart |
| Trace server  | Token only if specified             | Always with a token, a random one if none is specified                       |

The run configuration can define a name for the run. The trace window shows it, and _Start File_ keeps it. If the additional options contain
`-ws:port <number>`, other programs can use the name to send events, e.g. to `ws://127.0.0.1:5600/<name>`.

In both modes, the trace server can only be reached from the same computer. There are no breakpoints, but the trace window can pause sessions and
execute them step by step.

javaFSM is part of the plugin and is executed with the Java of the IDE. ruFSM has to be installed, including the trace server that is not part of the
default features:

```
cargo install ruFsm --features TraceServer,WebSocketEventIOProcessor
```

#### Trace Window

The tool window _FSM Trace_ has a tab for each started runtime. It shows sessions, active states and traces, sends events, evaluates expressions,
and executes sessions step by step. _Start File_ in the toolbar starts the current version of the file and replaces the running one. If the
program ends, the tab shows whether it was stopped or has failed, with a link to its console.

_Overview_ shows all levels of the FSM at once, _Editor Layout_ the diagram as in the editor, but read-only and with the active states. By default it
follows the active states into inner levels. It needs the version of the file that was started, so it is not available for an FSM on another computer
or if the file was changed before the trace window could read it.

_Connect to Running FSM_ (+) opens a tab to connect to a program that is already running, e.g.

```
rufsm -trace:port 4711 examples/TrafficLight.scxml
```

#### Examples

The folder [examples](examples) contains state machines that run by themselves, driven by delayed events. The data `SPEED` of the larger ones
shortens all delays.

| File                                                 | Shows                                                                                    |
|------------------------------------------------------|------------------------------------------------------------------------------------------|
| [TrafficLight.scxml](examples/TrafficLight.scxml)       | A simple loop. It has to be started by the event `switch`                                |
| [RailwayCrossing.scxml](examples/RailwayCrossing.scxml) | Parallel regions that are synchronized by events and `In()`                              |
| [ProductionLine.scxml](examples/ProductionLine.scxml)   | Four levels with parallel stations, a deep history after interruptions and a retry after a timeout |
| [WashingMachine.scxml](examples/WashingMachine.scxml)   | Loops with counters, `done.state` events, and a program that can be paused               |
| [Elevator.scxml](examples/Elevator.scxml)               | Decisions by conditions, calculated delays, additional calls by the event `call` with the parameter `floor` |

#### Settings

_Settings / Languages & Frameworks / SCXML SDK_ contains the folders for included files and the drawing options of the diagrams, both are stored in the
project. The locations of the runtimes are stored for this computer only and are used by all projects. For ruFSM this can also be the folder of the
Cargo project, it is then built before the start.

_Settings / Editor / Color Scheme / SCXML_ contains the color of active states and transitions in the trace window. All other colors of the
diagrams are the ones of the text editor.

### Build

The project needs the current development version of javaFSM. If the project javaFSM exists beside this one (`../javaFSM`, or the folder specified by
the Gradle property `javaFsmPath`), it is built together with the plugin. Otherwise the artifacts have to be available in a Maven repository.

| Command                                    |                                                                                    |
|--------------------------------------------|------------------------------------------------------------------------------------|
| `gradlew runIde`                           | Starts an IDE with the plugin                                                      |
| `gradlew runLocalIde -PlocalIde=<folder>`  | Same with an installed IDE, but with separate settings                             |
| `gradlew buildPlugin`                      | Creates the archive in `build/distributions`, can be installed by _Install Plugin from Disk_ |
| `gradlew test -Prufsm=<program>`           | Executes the tests. Without the property, the tests with ruFSM are skipped          |
| `gradlew verifyPlugin -PlocalIde=<folder>` | Checks the compatibility with an installed IDE                                     |

### Plan

+ Editors for Executable Content with syntax/context support (language injection or some special LanguageTextField?)
+ IntelliJ Language Support for Executable Content: 
  + ECMAScript
  + Expression Language.

