package gr1mly4memes.felt.gradle.tasks

import groovy.json.JsonOutput
import gr1mly4memes.felt.gradle.Utils
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ComponentIdentifier
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class GenerateInstallerInfo extends DefaultTask {

    private String minecraftVersion, fabricLoaderVersion
    private Configuration configuration, fabricExtra

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getFabricLoaderJar()

    @Classpath
    Configuration getConfiguration() {
        return configuration
    }

    void setConfiguration(Configuration configuration) {
        this.configuration = configuration
    }

    @Classpath
    Configuration getFabricExtra() {
        return fabricExtra
    }

    void setFabricExtra(Configuration fabricExtra) {
        this.fabricExtra = fabricExtra
    }

    @Input
    String getMinecraftVersion() {
        return minecraftVersion
    }

    void setMinecraftVersion(String minecraftVersion) {
        this.minecraftVersion = minecraftVersion
    }

    @Input
    String getFabricLoaderVersion() {
        return fabricLoaderVersion
    }

    void setFabricLoaderVersion(String fabricLoaderVersion) {
        this.fabricLoaderVersion = fabricLoaderVersion
    }

    static boolean isBundledChatLibrary(ComponentIdentifier id) {
        return id instanceof ModuleComponentIdentifier && (
                (id.group == 'net.kyori' && id.module.startsWith('adventure-')) ||
                        (id.group == 'net.md-5' && id.module == 'bungeecord-chat'))
    }

    private static Map<String, String> configurationArtifacts(Configuration conf) {
        def artifacts = new TreeMap<String, String>()
        conf.resolvedConfiguration.resolvedArtifacts.each { artifact ->
            def id = artifact.id.componentIdentifier
            if (id instanceof ModuleComponentIdentifier && artifact.extension == 'jar' && !isBundledChatLibrary(id)) {
                def module = artifact.moduleVersion.id
                def coordinate = "${module.group}:${module.name}:${module.version}"
                if (artifact.classifier) {
                    coordinate += ":${artifact.classifier}"
                }
                artifacts.put(coordinate.toString(), Utils.sha1(artifact.file))
            }
        }
        return artifacts
    }

    @TaskAction
    void run() {
        def libraries = configurationArtifacts(this.configuration)
        def fabricLibraries = configurationArtifacts(this.fabricExtra)
        libraries.each { coordinate, hash ->
            if (fabricLibraries.get(coordinate) != hash) {
                throw new IllegalStateException("Fabric installer overrides shared library ${coordinate}")
            }
            fabricLibraries.remove(coordinate)
        }
        def output = [
                installer  : [
                        minecraft       : minecraftVersion,
                        fabricLoader    : fabricLoaderVersion,
                        fabricLoaderHash: Utils.sha1(fabricLoaderJar.get().asFile),
                ],
                libraries  : libraries,
                fabricExtra: fabricLibraries
        ]
        outputs.files.singleFile.text = JsonOutput.toJson(output)
    }
}
