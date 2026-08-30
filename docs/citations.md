# Third-Party Licenses

This project is built with Scala 3 and sbt, and depends on the open-source libraries listed below. This file exists to document what those licenses require and to give credit to their authors. It does not itself restate the license texts, which are linked below for reference.

## Language & build tooling

| Component | Version | License | Notes |
|---|---|---|---|
| [Scala](https://www.scala-lang.org/) | 3.3.8 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) | Compiler and standard library. |
| [sbt](https://www.scala-sbt.org/) | 1.9.8 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) | Build tool; pinned in `project/build.properties`. |
| [sbt-assembly](https://github.com/sbt/sbt-assembly) | 2.1.5 | [MIT License](https://opensource.org/licenses/MIT) | sbt plugin used to build the standalone fat jar; declared in `project/plugins.sbt`. |

## Runtime dependencies

| Component | Version | License | Notes |
|---|---|---|---|
| [ScalaFX](https://www.scalafx.org/) | 21.0.0-R32 | [BSD 3-Clause License](https://opensource.org/licenses/BSD-3-Clause) | Scala wrapper over JavaFX used for the UI layer. |
| [OpenJFX / JavaFX](https://openjfx.io/) (`base`, `controls`, `fxml`, `graphics`, `media`, `swing`, `web`) | 21 | [GPL v2 with the Classpath Exception](https://openjdk.org/legal/gplv2+ce.html) | Underlying UI toolkit. The Classpath Exception permits linking this library into an application without that application being subject to the GPL. |
| [ScalikeJDBC](https://scalikejdbc.org/) (`scalikejdbc`, `scalikejdbc-config`) | 4.3.0 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) | Data access layer used by the repository classes in `model/`. |
| [Apache Derby](https://db.apache.org/derby/) (`derby`, `derbyshared`, `derbytools`) | 10.16.1.1 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) | Embedded relational database; runs in-process, no external server. |
| [Logback Classic](https://logback.qos.ch/) | 1.5.6 | Dual-licensed: [EPL v1.0](https://www.eclipse.org/legal/epl-v10.html) or [LGPL v2.1](https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html) | Logging backend for SLF4J, used by ScalikeJDBC/Derby. |
| [Tototoshi/Scala-CSV](https://github.com/tototoshi/scala-csv) (`CSVReader`) | 2.0.0 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) | Read the lines from sample data CSV files. |
