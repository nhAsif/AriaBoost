import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class ComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            extensions.configure<LibraryExtension> {
                buildFeatures {
                    compose = true
                }
            }

            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
            dependencies {
                val bom = libs.findLibrary("androidx-compose-bom").get()
                add("api", platform(bom))
                add("api", libs.findLibrary("androidx-compose-ui").get())
                add("api", libs.findLibrary("androidx-compose-ui-graphics").get())
                add("api", libs.findLibrary("androidx-compose-foundation").get())
                add("api", libs.findLibrary("androidx-compose-animation").get())
                add("api", libs.findLibrary("androidx-compose-material3").get())
            }
        }
    }
}
