# Repository Guidelines

## Project Structure & Module Organization

This is a Maven-based Java 8 SDK for YuShi LAPI integration. Source code lives under `src/main/java`. The main package is `com.xsy.yushi.lapi`, with configuration classes in `config`, enums in `enums`, and subscription/message handling in `handle`. Supporting HTTP, thread, and bean utilities live under `com.uni.*`. Vendor/API reference material is stored in `doc/`; keep generated build output in `target/` out of version control.

## Build, Test, and Development Commands

- `mvn compile`: compiles the SDK and generates attached sources through the configured source plugin.
- `mvn test`: runs unit tests when present through Spring Boot's test starter.
- `mvn clean package`: creates the distributable JAR under `target/`.
- `mvn deploy`: publishes to the configured internal Nexus release repository; use only with maintainer approval and correct credentials.

This project depends on internal Maven repositories, including `com.xsy:device-config`; ensure access to the configured Nexus mirror before building.

## Coding Style & Naming Conventions

Use Java 8-compatible syntax. Match the existing style: tabs for indentation in Java files, package-private structure by feature, and Lombok annotations such as `@Data`, `@Slf4j`, and `@EqualsAndHashCode` where already established. Use PascalCase for classes and enums, camelCase for methods and fields, and uppercase names for constants. Keep Spring configuration classes in `config` and message-processing abstractions in `handle`.

## Testing Guidelines

There is currently no checked-in `src/test/java` tree. Add tests there when changing behavior, using JUnit/Spring Boot test conventions from `spring-boot-starter-test`. Name test classes after the unit under test, for example `YuShiLapiSDKTest`. Prefer focused unit tests for config URL generation, duplicate subscription behavior, and handler dispatch before adding broader integration tests.

## Commit & Pull Request Guidelines

Recent commits follow a Conventional Commits style with a scoped prefix, for example `feat(LAPI): avoid duplicate subscription`; Chinese summaries are also used in history. Use `feat`, `fix`, `docs`, or `refactor` with the `LAPI` scope when appropriate. Pull requests should summarize the behavior change, list verification commands such as `mvn test` or `mvn clean package`, note any Nexus or device-environment requirements, and call out changes to subscription lifecycle, ports, or external API payloads.

## Security & Configuration Tips

Do not commit credentials, device IPs, or local IDE files. Keep environment-specific values in consuming applications or external configuration, not in SDK defaults. Treat `doc/` API archives as reference material and avoid modifying them unless replacing with an updated official version.
