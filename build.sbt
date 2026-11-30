/*
 * Copyright 2001-2016 Artima, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import com.typesafe.tools.mima.core._
import sbt.util.{ Level => _, _ }

import sbt.io.Path._
import Dependencies.publishedScalaVersions
import Dependencies.resolveScalaVersion
import Dependencies.scala213Version

// Keep in sync with the Selenium and HtmlUnit driver versions Play's play-test-browser depends on (Play uses Selenide)
val SeleniumVersion          = "4.54.0"
val SeleniumHtmlunitVersion  = "4.54.0"
val MockitoVersion           = "5.24.0"
val ScalatestVersion         = "3.2.20"
val ScalatestSeleniumVersion = ScalatestVersion + ".0"
val ScalatestMockitoVersion  = ScalatestVersion + ".0"

ThisBuild / resolvers += Resolver.sonatypeCentralSnapshots
// To make use of Pekko snapshots uncomment following two resolvers:
ThisBuild / resolvers += Resolver.ApacheMavenSnapshotsRepo
// ThisBuild / resolvers += Resolver.sonatypeRepo("snapshots")

// Customise sbt-dynver's behaviour to make it work with tags which aren't v-prefixed
ThisBuild / dynverVTagPrefix := false

// Sanity-check: assert that version comes from a tag (e.g. not a too-shallow clone)
// https://github.com/dwijnand/sbt-dynver/#sanity-checking-the-version
Global / onLoad := (Global / onLoad).value.andThen { s =>
  dynverAssertTagVersion.value
  s
}

val previousVersion: Option[String] = Some("7.0.0")

lazy val mimaSettings = Seq(
  mimaBinaryIssueFilters ++= Seq(
    ProblemFilters.exclude[DirectMissingMethodProblem]("org.scalatestplus.play.ChromeFactory.<clinit>"),
    ProblemFilters.exclude[DirectMissingMethodProblem]("org.scalatestplus.play.FirefoxFactory.<clinit>"),
  ),
  mimaPreviousArtifacts := previousVersion.map(organization.value %% name.value % _).toSet
)

lazy val commonSettings = Seq(
  scalaVersion             := resolveScalaVersion(sys.props.getOrElse("scala.version", scala213Version)),
  crossScalaVersions       := publishedScalaVersions,
  Test / parallelExecution := false,
  Test / testOptions += Tests.Argument(TestFrameworks.ScalaTest, "-oTK"),
  headerLicense := Some(
    HeaderLicense.Custom(
      """|Copyright 2001-2022 Artima, Inc.
         |
         |Licensed under the Apache License, Version 2.0 (the "License");
         |you may not use this file except in compliance with the License.
         |You may obtain a copy of the License at
         |
         |     http://www.apache.org/licenses/LICENSE-2.0
         |
         |Unless required by applicable law or agreed to in writing, software
         |distributed under the License is distributed on an "AS IS" BASIS,
         |WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
         |See the License for the specific language governing permissions and
         |limitations under the License.
         |""".stripMargin
    )
  )
)

lazy val `scalatestplus-play-root` = project
  .in(file("."))
  .aggregate(`scalatestplus-play`)
  .settings(commonSettings)
  .settings(
    mimaPreviousArtifacts := Set.empty,
    publish / skip        := true
  )

lazy val `scalatestplus-play` = project
  .in(file("module"))
  .enablePlugins(Omnidoc, Playdoc)
  .configs(Docs)
  .settings(
    commonSettings,
    mimaSettings,
    organization         := "org.scalatestplus.play",
    organizationName     := "The Play Framework Project",
    organizationHomepage := Some(uri("https://playframework.com")),
    homepage             := Some(uri(s"https://github.com/playframework/${Omnidoc.repoName}")),
    licenses             := Seq("Apache-2.0" -> uri("https://www.apache.org/licenses/LICENSE-2.0.html")),
    libraryDependencies ++= Seq(
      ws,
      pekkoHttpServer % Test,
      playTest,
      "org.scalatest"      %% "scalatest-wordspec"     % ScalatestVersion,
      "org.scalatest"      %% "scalatest-flatspec"     % ScalatestVersion % Test,
      "org.scalatest"      %% "scalatest-mustmatchers" % ScalatestVersion,
      "org.scalatestplus"  %% "mockito-5-23"           % ScalatestMockitoVersion,
      ("org.scalatestplus" %% "selenium-4-41"          % ScalatestSeleniumVersion)
        // brings the old htmlunit-driver (HtmlUnit 2.x), which contains the same HtmlUnitDriver class as htmlunit3-driver
        .excludeAll(ExclusionRule("org.seleniumhq.selenium", "htmlunit-driver")),
      "org.seleniumhq.selenium" % "selenium-java"    % SeleniumVersion,
      "org.seleniumhq.selenium" % "htmlunit3-driver" % SeleniumHtmlunitVersion
    ),
    Compile / doc / scalacOptions ++= Seq("-doc-title", "ScalaTest + Play, " + version.value),
    doc / javacOptions := Seq("-source", "17"),
    Test / fork        := true,
    Test / javaOptions ++= List(
      "-Dwebdriver.firefox.logfile=/dev/null", // disable GeckoDriver logs polluting the CI logs
    ),
    scalacOptions ++= Seq("-release", "17", "-deprecation", "-feature", "-unchecked", "-encoding", "utf8") ++
      (CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, 13)) => Seq("-Xsource:3")
        case _             => Seq.empty
      }) ++ (if (scalaVersion.value.startsWith("3.3.")) Seq("-Yfuture-lazy-vals") else Seq.empty),
    javacOptions ++= Seq("-encoding", "UTF-8", "-Xlint:-options", "--release", "17"),
    developers += Developer(
      "playframework",
      "The Play Framework Contributors",
      "contact@playframework.com",
      uri("https://github.com/playframework")
    ),
    pomIncludeRepository := { _ =>
      false
    }
  )

lazy val docs = project
  .in(file("docs"))
  .enablePlugins(PlayDocsPlugin)
  .configs(Docs)
  .settings(
    commonSettings,
    publish / skip := true,
    libraryDependencies ++= Seq(
      "org.mockito" % "mockito-core" % MockitoVersion % Test,
    ),
    scalacOptions ++= {
      CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, _)) => Seq("-Xsource:3")
        case _            => Seq.empty
      }
    },
    PlayDocsKeys.scalaManualSourceDirectories := (baseDirectory.value / "manual" / "working" / "scalaGuide" ** "code")
      .get(),
    PlayDocsKeys.resources += Def.uncached {
      val apiDocs = (`scalatestplus-play` / Compile / doc).value
      // Copy the docs to a place so they have the correct api/scala prefix
      val apiDocsStage = target.value / "api-docs-stage"
      val cacheFile    = streams.value.cacheDirectory / "api-docs-stage"
      val mappings = apiDocs.allPaths.filter(!_.isDirectory).get().pair(relativeTo(apiDocs)).map { case (file, path) =>
        file -> apiDocsStage / "api" / "scala" / path
      }
      Sync.sync(CacheStore(cacheFile))(mappings)
      PlayDocsDirectoryResource(apiDocsStage)
    },
    SettingKey[Seq[File]]("migrationManualSources") := Nil
  )
  .dependsOn(`scalatestplus-play`)

addCommandAlias(
  "validateCode",
  List(
    "+ headerCheckAll",
    "scalafmtSbtCheck",
    "+ scalafmtCheckAll",
  ).mkString(";")
)
