plugins {
  id("mod.base-conventions")
}

dependencies {
  paperweight.paperDevBundle(libs.versions.paper)

  compileOnly(libs.ignite)
  compileOnly(libs.mixin)
  testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
}

tasks.test {
  useJUnitPlatform()
}

tasks.processResources {
  val modVersion = project.version.toString()
  inputs.property("version", modVersion)
  filesMatching("ignite.mod.json") {
    expand("version" to modVersion)
  }
}

tasks.withType<Jar>().configureEach {
  from(listOf("LICENSE", "LICENSE-Ignite", "NOTICE")) {
    into("META-INF")
  }
}
