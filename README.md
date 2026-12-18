# Lightwell Network API Demo Companion Application

This Quarkus servlet reads XML purchase orders from suppliers and returns the order count and total units. It uses Apache Commons IO’s `XmlStreamReader` to detect the file encoding before parsing the orders. The demo deliberately starts with Commons IO 2.11.0 and Quarkus 2.8.2.Final, which pulls in Quarkus HTTP 4.1.8 through Undertow. Run this legacy example locally with the supplied files only.

## Sample Application Usage

Use JDK 17 and Maven 3.9. Check the Java version with `mvn -v`. The baseline works without Lightwell credentials.

```sh
mvn clean package dependency:tree -Dscope=runtime
./smoke-test.sh
java -jar target/quarkus-app/quarkus-run.jar
```

From a second terminal in this folder, send the file as the raw request body.

```sh
curl -i -H 'Content-Type: application/xml' --data-binary @samples/orders.xml http://127.0.0.1:8080/imports
```

Expect HTTP 200 and `{"orders":3,"units":12}`. Substitute `samples/duplicate.xml` to see HTTP 400 for a repeated order ID. Stop the server with Ctrl+C. The smoke test uses `curl` and `iconv` and manages its own server on port 18082. Set `PORT` to change the test port.

The [sample XML](samples/orders.xml) contains an `orders` root with one or more `order` elements. Each order needs a unique ID like `ORD-1001` and one `quantity` from 1 to 9999 without leading zeros. The request limit is 64 KiB. The parser rejects DTDs and disables external entities.

## Find verified builds and security fixes with Lightwell and Claude Code

Which of this application's dependencies can you get from Lightwell at the versions Maven already selects? You can check the Lightwell Network catalog without running the servlet, changing the POM or configuring a Maven repository.

### Install the Lightwell skills

In addition to JDK 17 and Maven 3.9, you'll need Git, Python 3, Claude Code and a Red Hat account with access to Lightwell. Follow the [Network API access instructions](https://github.com/lightwell-experience/lightwell-skills/blob/main/.claude/skills/network-api/SKILL.md#one-time-setup-service-account--group) and export your credentials in the terminal where you'll start Claude Code. Keep credentials out of the project and chat.

Run `claude` from the root of this project. In Claude Code (v2.1.337 or later), install the [Lightwell skills](https://github.com/lightwell-experience/lightwell-skills).

```text
/plugin install lightwell-experience/lightwell-skills
```

Open `/plugin` and check **Installed** for `lightwell-skills`. You only need to install it once.

### Check the runtime dependencies

Ask Claude to resolve the dependency tree, including libraries brought in by Quarkus.

> /lightwell-skills:network-api Resolve this project's Maven runtime dependency tree. Which dependencies have verified builds or security fixes in Lightwell for the exact versions we use? Match the Maven group ID, artifact ID and upstream version. Show only the Validated and Remediated tiers, grouped by tier. Count each dependency once per tier and report failed lookups separately from missing matches. Leave the project files unchanged.

In the example run, Maven resolved 83 dependencies. Lightwell had Validated builds for 27 of them. Five of those also had Remediated builds. Results can change as the catalog grows and depend on your account's access.

### Check the advisories

Continue in the same conversation.

> What would the latest public backports you found for `quarkus-http-core` and `commons-io` fix? Explain each issue in plain English and include the full build version, Lightwell advisory ID and CVEs.

That completes the catalog lookup. The optional steps below require access to the Lightwell Maven repositories.

## Compare builds when you have repository access

### Validated builds

The `validated` profile keeps the existing versions and adds Lightwell Validated for both application and plugin dependencies. The Quarkus build extension can fetch SLF4J before Maven resolves the application dependencies. Both lookups need the same repository. Configure [Maven credentials](https://docs.redhat.com/en/documentation/lightwell_network/current/configure-configure_java_build_tool) in `~/.m2/settings.xml` using the server ID `lightwell-validated`. The registry credentials are separate from the catalog offline token.

If your settings already activate `lightwell-validated`, Maven can use that repository even without `-Pvalidated`. Use a fresh cache for this comparison so an earlier Maven Central download cannot mask the source.

```sh
cache=$(mktemp -d)
mvn -Dmaven.repo.local="$cache" -Pvalidated clean package dependency:tree -Dscope=runtime -DoutputFile=target/runtime.txt && ./smoke-test.sh
grep 'slf4j-api-1.7.36.jar>' "$cache/org/slf4j/slf4j-api/1.7.36/_remote.repositories"
```

For a direct download, look for `slf4j-api-1.7.36.jar>lightwell-validated=`. If a repository manager supplied the artifact, check its upstream records. Maven Central remains a fallback, so a successful build alone cannot confirm the source.

### Add security fixes

Enable the Remediated repository in Maven settings or your repository manager. Keep the same shell and cache for the following commands.

```sh
mvn -Dmaven.repo.local="$cache" -Pvalidated,remediated clean package dependency:tree -Dscope=runtime -DoutputFile=target/runtime.txt && ./smoke-test.sh
```

Check `target/runtime.txt` and `target/quarkus-app/lib/main` for all four Quarkus HTTP modules at `4.1.8.rhlw-00007` and Commons IO at `2.11.0.rhlw-00011`. The smoke tests check importer behavior only. They do not establish vulnerability reachability or prove remediation.
