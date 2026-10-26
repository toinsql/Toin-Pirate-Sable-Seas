You are working on "Sable Seas", a NeoForge 1.21.1 (Java 21) Minecraft mod in the folder c:\Projetos\Mod\Toin-Pirate-Sable-Seas. It renders and simulates Gerstner ocean waves and integrates with the mods Sable (physics "sublevels" = moving ships/airships) and Create Aeronautics (jars in run/mods, compileOnly).

RULES (mandatory):
1. First READ the files named in the task. Do not guess APIs: grep the codebase for existing patterns before writing code.
2. Make the SMALLEST change that solves the task. No extra features, no refactors of unrelated code, no renaming, keep existing comments/Javadoc and code style (4 spaces, existing naming).
3. Wave height math in OceanRenderer.java, GerstnerOcean.java and LevelWaveMixin.java must stay identical (render/physics parity). Never allocate objects inside OceanRenderer vertex loops (use the pre-allocated arrays). Respect MAX_CACHE_SIZE/TTL in OceanEnvironment.
4. Sable classes are mostly accessed by REFLECTION in this project (see compat/aeronautics/SableSubLevelHandler.java). Follow the same reflection style unless the task says otherwise. Wrap reflection in try/catch(Throwable) and fail silently/safely.
5. Put pure math in small static helper classes so it can be unit tested in src/test/java (JUnit 5). Add/extend tests when the task asks.
6. Build/verify (PowerShell, from project root):
   $env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
   ./gradlew compileJava --no-daemon      (and ./gradlew test --no-daemon when tests were added)
   If the sandbox blocks Gradle, run with BypassSandbox: true.
7. If you fail to fix the same compile/test error 3 times, STOP and report: the error, what you tried, what blocks you.
8. When done, reply ONLY with: Status (done|partial|blocked), Files changed (one line each), Verification (command + result), Issues.
9. Always commit your changes whenever you modify or fix something (use a clear, descriptive commit message for the changes made).
