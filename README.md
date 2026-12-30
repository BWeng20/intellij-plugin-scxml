## SCXML Sdk

IntelliJ and Gradle Plugins for modeling and integration of Harel Statecharts via _State Chart XML (SCXML)_.

Harel Statecharts are an extended form of Finit-State Machines (FSM). Harel Statecharts are part of Unified Modeling Language (UML).

[SCXML](https://www.w3.org/TR/scxml/) is not only a XML Schema, it specifies also a generic state-machine-based execution environment with an implementation in pseudocode.

This project tries to support graphical editing and execution on different platforms. 
The SCXML pseudocode from W3C is implemented as re-usable Java-library and as Rust application.

### === CONSTRUCTION SITE ===


Plan:
+ Graphical SCXML Editor for IntelliJ
  + SCXML Schema to support manual editor (done).
  + Interactive Graphical representation (using SVG).
  + Extension of SCXML-files to store graphical properties: [graph.xsd](src/main/resources/xsd/graph.xsd).
  + Editors for Executable Content with syntax/context support (language injection or some special LanguageTextField?)
+ IntelliJ Language Support for Executable Content: 
  + ECMAScript
  + Expression Language.
+ FSM Runtime: see javaFSM
+ Gradle Plugin
  + Generator for SVG from enriched SCXML.

### SVG

_TODO_