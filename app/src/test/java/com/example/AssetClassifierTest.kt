package com.example

import com.example.core.AssetCategory
import com.example.core.AssetClassifier
import com.example.core.FormatUtils
import com.example.core.GameEngineDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetClassifierTest {

    @Test
    fun classifiesGameAssetsIntoSeparateFolders() {
        assertEquals(AssetCategory.GRAPHICS_IMAGES, AssetClassifier.classify("assets/textures/truck_body.png"))
        assertEquals(AssetCategory.ANIMATIONS, AssetClassifier.classify("res/anim/fade_in.xml"))
        assertEquals(AssetCategory.ANIMATIONS, AssetClassifier.classify("assets/spine/hero.skel"))
        assertEquals(AssetCategory.VEHICLES_3D_MODELS, AssetClassifier.classify("assets/models/heavy_truck.glb"))
        assertEquals(AssetCategory.COLORS_SHADERS, AssetClassifier.classify("res/values/colors.xml"))
        assertEquals(AssetCategory.COLORS_SHADERS, AssetClassifier.classify("assets/shaders/water.glsl"))
        assertEquals(AssetCategory.WEB_ASSETS, AssetClassifier.classify("assets/www/index.html"))
        assertEquals(AssetCategory.WEB_ASSETS, AssetClassifier.classify("assets/www/game.js"))
        assertEquals(AssetCategory.NATIVE_CPP, AssetClassifier.classify("lib/arm64-v8a/libil2cpp.so"))
        assertEquals(AssetCategory.NATIVE_CPP, AssetClassifier.classify("jni/engine_core.cpp"))
        assertEquals(AssetCategory.AUDIO_VIDEO, AssetClassifier.classify("assets/sfx/engine_rev.ogg"))
        assertEquals(AssetCategory.APK_CORE, AssetClassifier.classify("AndroidManifest.xml"))
    }

    @Test
    fun groupsVehiclesAndAbisCorrectly() {
        assertEquals(
            "vehicles_trucks",
            AssetClassifier.subFolderFor("assets/models/cargo_truck.fbx", AssetCategory.VEHICLES_3D_MODELS)
        )
        assertEquals(
            "arm64-v8a",
            AssetClassifier.subFolderFor("lib/arm64-v8a/libunity.so", AssetCategory.NATIVE_CPP)
        )
        assertEquals(
            "vehicles_textures",
            AssetClassifier.subFolderFor("assets/textures/truck_wheel.png", AssetCategory.GRAPHICS_IMAGES)
        )
    }

    @Test
    fun detectsUnityAndHtml5Engines() {
        assertEquals(
            "Unity Engine (IL2CPP)",
            GameEngineDetector.detect(
                setOf("lib/arm64-v8a/libunity.so", "lib/arm64-v8a/libil2cpp.so"),
                setOf("arm64-v8a")
            )
        )
        assertEquals(
            "HTML5 / WebView Game",
            GameEngineDetector.detect(setOf("assets/www/index.html", "classes.dex"), emptySet())
        )
        assertEquals(
            "Unreal Engine",
            GameEngineDetector.detect(setOf("lib/arm64-v8a/libue4.so", "assets/main.pak"), setOf("arm64-v8a"))
        )
    }

    @Test
    fun blocksZipSlipTraversalAndFormatsMultiGbSizes() {
        assertNull(FormatUtils.sanitizeEntryPath("../../etc/passwd"))
        assertEquals("assets/car.png", FormatUtils.sanitizeEntryPath("/assets/car.png"))
        assertTrue(FormatUtils.formatBytes(10L * 1024L * 1024L * 1024L).contains("10.00 GB"))
    }
}
