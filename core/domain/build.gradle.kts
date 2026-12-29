import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlinx.kover")
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation("junit:junit:4.13.2")
}

kover {
    reports {
        filters {
            excludes {
                classes("*$\$serializer")
                packages("com.dwyanelin.voiceshortcuts.domain.model")
            }
        }
        verify {
            rule("Domain Exemplary Coverage (Google Standard: >=90% Line, >=75% Branch)") {
                bound {
                    minValue.set(90)
                    coverageUnits.set(CoverageUnit.LINE)
                }
                bound {
                    minValue.set(75)
                    coverageUnits.set(CoverageUnit.BRANCH)
                }
            }
        }
    }
}
