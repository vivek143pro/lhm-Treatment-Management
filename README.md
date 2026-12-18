# LHM Treatment Management - Assignment 2

Java 17+ and Maven. Opens directly in VS Code (Extension Pack for Java) or NetBeans.

## Run the programs
- Task 1 demo: run `src/main/java/lhm/Main.java`
- Task 2 demo (all 13 OCL constraints): run `src/main/java/lhm/OclDemo.java`

## Run the tests (JUnit 5)
- VS Code: open the Testing panel (flask icon) and press Run All Tests, or open a test class and click Run Test.
- Terminal: `mvn test`   (the coverage report is written to `target/site/jacoco/index.html`)

## Test classes (src/test/java/lhm)
- TestFixture - seed data used by every test
- OclConstraintsTest - tests derived from OCL-01 to OCL-13
- UseCaseFlowTest - main scenario, alternative flows A1-A5, exception flows E1-E4
- TreatmentItemAndEstimateTest - cost rules (polymorphism)
- BridgeNotificationTest - Bridge pattern: notifications and channels
- RecordsGatewayTest - Records System boundary
- PeopleAndModelTest - inheritance, getters, read-only collections

Packages: lhm.domain, lhm.notification (Bridge), lhm.gateway, lhm.service (facade + ITreatmentCourseService),
lhm.exception, lhm.util (Require, Ocl).
