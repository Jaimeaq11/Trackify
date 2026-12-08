// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
}

layout.buildDirectory.set(file("C:/AndroidBuilds/Trackify/build"))

allprojects {
    layout.buildDirectory.set(file("C:/AndroidBuilds/Trackify/${rootProject.name}${project.path.replace(':', '_')}/build"))
}