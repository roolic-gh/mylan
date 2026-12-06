# Maven Build References

< Back to [TOC](index.md) / [References](refs.md)

References below describe [Maven](https://maven.apache.org) related solutions used in current project:

- [Project structure and dependencies](#project-structure)
- [Test coverage report using Jacoco](#test-coverage-report)
- Packaging external non-java resources (TBD)
 
### Project Structure

#### Structural artifacts

Project artifacts are groupped by purpose and placed within dedicated folders like `media`, `transport` and `services` for ease of navigation and management and manage. In Maven context all these _structural_ folders (including the root one) require to be defined as Maven artifacts themseleves. Corresponding `pom.xml` files contain nothing but list of modules (subfolders) and instruction to omit `install` and `publish` phases of a build (via corresponding properties). So these _structural_ artifacts are only used on build and never put into (requested from) the repository. 

See the root level [pom.xml](../pom.xml) as example.

#### Dependency management

Actual artifacts with compilable code do share same build steps and may contain same dependencies. In order to simplify each artifact description and manage dependencies the [parent](../parent/pom.xml) artifact is used for each artifact to inherit from. 

All the dependencies with exact versions are described in `<dependencyManagement>` and `<pluginManagement>` sections so the child artifact can reference any dependency without a version.

Project artifact dependencies are aggregated into a [bom](../bom/pom.xml) artifact. It is also included into parent one (as dependency) so any project artifact may reference another project artifact without a version.

#### See also

- [Introduction to the Dependency Mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html) @Maven 


### Test Coverage Report

Test coverage report is generated using JaCoCo Maven plugin in two stages: 

- Coverage data is collected using dedicated Java agent (`prepare-agent` goal) monitoring `test` phase of each artifact build. The maven definition is described in a parent [pom.xml](../parent/pom.xml)
- All artifact reports are aggreagated into single one with taking into account cross-artifact coverage. Aggregation is performed via dedicated [coverage](../coverage/pom.xml) artifact build (`report` goal). 

Report can be accessed after full project build at `coverage/target/site/jacoco-aggregate/index.html` in HTML format.

 See also

 - [Documentation](https://www.jacoco.org/jacoco/trunk/doc/index.html) @JaCoCo
- [Intro to JaCoCo](https://www.baeldung.com/jacoco) @Baeldung


###