package com.example.core

import java.util.Locale

enum class AssetCategory(
    val folderName: String,
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val colorKey: String
) {
    GRAPHICS_IMAGES(
        folderName = "01_Graphics_Images",
        displayName = "Graphics & Images",
        shortLabel = "Images",
        description = "PNG, JPG, WebP, SVG, KTX, ASTC, DDS textures & sprites",
        colorKey = "cyan"
    ),
    ANIMATIONS(
        folderName = "02_Animations",
        displayName = "Animations & Motion",
        shortLabel = "Anim",
        description = "Lottie, Spine, GIF, anim XML, rig & timeline files",
        colorKey = "violet"
    ),
    VEHICLES_3D_MODELS(
        folderName = "03_Vehicles_3D_Models",
        displayName = "Vehicles, 3D & Game Objects",
        shortLabel = "3D / Vehicles",
        description = "OBJ, FBX, GLB, GLTF, prefabs, trucks, cars & scene assets",
        colorKey = "amber"
    ),
    COLORS_SHADERS(
        folderName = "04_Colors_Materials_Shaders",
        displayName = "Colors, Materials & Shaders",
        shortLabel = "Colors",
        description = "GLSL, HLSL, shaders, materials, palettes & color XML",
        colorKey = "rose"
    ),
    WEB_ASSETS(
        folderName = "05_Web_HTML_JS_CSS",
        displayName = "Web (HTML / JS / CSS)",
        shortLabel = "Web",
        description = "HTML pages, JavaScript, TypeScript, CSS & WebAssembly",
        colorKey = "sky"
    ),
    NATIVE_CPP(
        folderName = "06_Native_Cpp_Code",
        displayName = "Native C / C++ Libraries",
        shortLabel = "C / C++",
        description = "C/C++ sources, headers & compiled .so ABI libraries",
        colorKey = "red"
    ),
    APP_CODE_SCRIPTS(
        folderName = "07_App_Code_Scripts",
        displayName = "Code & Game Scripts",
        shortLabel = "Scripts",
        description = "Java, Kotlin, C#, Lua, Python, Godot GDScript & Smali",
        colorKey = "emerald"
    ),
    AUDIO_VIDEO(
        folderName = "08_Audio_Video",
        displayName = "Audio, SFX & Video",
        shortLabel = "Media",
        description = "MP3, WAV, OGG, WEM, MP4, WebM cutscenes & sound banks",
        colorKey = "orange"
    ),
    FONTS(
        folderName = "09_Fonts_Typography",
        displayName = "Fonts & Typography",
        shortLabel = "Fonts",
        description = "TTF, OTF, WOFF, WOFF2 & bitmap .fnt fonts",
        colorKey = "indigo"
    ),
    CONFIGS_DATA(
        folderName = "10_Configs_Data_XML_JSON",
        displayName = "Configs, XML & JSON Data",
        shortLabel = "Data",
        description = "JSON, XML, YAML, CSV, SQL, TXT, levels & balance configs",
        colorKey = "teal"
    ),
    APK_CORE(
        folderName = "11_APK_Core_Manifest",
        displayName = "APK Core & Manifest",
        shortLabel = "Core",
        description = "AndroidManifest, DEX bytecode, ARSC & signing META-INF",
        colorKey = "slate"
    ),
    OTHER(
        folderName = "12_Other_Files",
        displayName = "Other Binary Files",
        shortLabel = "Other",
        description = "Unclassified packs, caches & custom binary containers",
        colorKey = "muted"
    )
}

object AssetClassifier {
    private val imageExts = setOf(
        "png", "jpg", "jpeg", "webp", "svg", "bmp", "tga", "tif", "tiff",
        "ktx", "ktx2", "astc", "dds", "pvr", "etc", "etc2", "hdr", "exr", "avif", "ico", "psd"
    )
    private val animExts = setOf(
        "gif", "lottie", "spine", "skel", "atlas", "anim", "controller",
        "overridecontroller", "flr", "riv", "tgs", "bvh", "anm", "mot"
    )
    private val model3dExts = setOf(
        "obj", "fbx", "gltf", "glb", "dae", "3ds", "stl", "ply", "blend",
        "mesh", "prefab", "unity", "unity3d", "pak", "umap", "uasset", "uexp",
        "mdl", "md2", "md5mesh", "smd", "x3d", "scene", "tscn", "scn", "pck", "assetbundle"
    )
    private val shaderColorExts = setOf(
        "mat", "material", "mtl", "shader", "glsl", "vert", "frag", "geom",
        "comp", "hlsl", "cg", "cginc", "spv", "fx", "palette", "pal", "ase", "act", "gpl"
    )
    private val webExts = setOf(
        "html", "htm", "xhtml", "js", "mjs", "cjs", "jsx", "ts", "tsx",
        "css", "scss", "sass", "less", "wasm", "wat", "map"
    )
    private val nativeCppExts = setOf(
        "c", "cc", "cpp", "cxx", "h", "hh", "hpp", "hxx", "so", "a", "o", "lib", "dll"
    )
    private val scriptCodeExts = setOf(
        "java", "kt", "kts", "cs", "lua", "luac", "py", "gd", "gdscript",
        "smali", "rb", "sh", "bat", "ps1", "groovy", "gradle", "pro", "jar", "swift"
    )
    private val mediaExts = setOf(
        "mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "mid", "midi",
        "mp4", "m4v", "webm", "mkv", "avi", "mov", "3gp", "bank", "fsb", "bnk", "wem", "awb", "acb"
    )
    private val fontExts = setOf("ttf", "otf", "woff", "woff2", "fnt", "bdf", "ttc")
    private val dataExts = setOf(
        "json", "xml", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties",
        "csv", "tsv", "txt", "md", "sql", "db", "sqlite", "sqlite3", "plist", "proto", "bytes", "asset"
    )

    private val vehicleKeywords = listOf(
        "truck", "lorry", "trailer", "cargo", "car", "vehicle", "auto", "sedan", "suv",
        "bus", "van", "jeep", "bike", "motor", "cycle", "scooter", "tank", "plane",
        "jet", "heli", "helicopter", "boat", "ship", "train", "wheel", "tire", "tyre",
        "chassis", "bumper", "cockpit", "headlight", "garage", "traffic", "tractor", "crane"
    )
    private val animKeywords = listOf("anim", "animator", "lottie", "spine", "rig", "tween", "motion", "cutscene", "keyframe")
    private val colorKeywords = listOf("color", "colour", "palette", "gradient", "theme", "style", "swatch", "tint", "material", "shader")
    private val characterKeywords = listOf("player", "hero", "enemy", "boss", "npc", "character", "avatar", "skin", "outfit", "zombie", "soldier")
    private val weaponKeywords = listOf("weapon", "gun", "rifle", "pistol", "sword", "blade", "bullet", "ammo", "missile", "bomb", "armor")
    private val mapKeywords = listOf("map", "road", "highway", "terrain", "ground", "track", "level", "stage", "world", "city", "building", "skybox", "env", "tree", "bridge")
    private val uiKeywords = listOf("hud", "menu", "button", "btn", "icon", "logo", "splash", "loading", "dialog", "panel", "badge", "ui_", "/ui/")
    private val endKeywords = listOf("gameover", "game_over", "victory", "winner", "endscreen", "end_screen", "ending", "finish", "outro", "credits", "result")

    fun classify(entryPath: String): AssetCategory {
        val lower = entryPath.lowercase(Locale.US).replace('\\', '/')
        val fileName = lower.substringAfterLast('/')
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "")

        // APK Core files first
        if (lower == "androidmanifest.xml" ||
            lower == "resources.arsc" ||
            lower.startsWith("meta-inf/") ||
            (lower.startsWith("classes") && ext == "dex") ||
            lower == "kotlin-tooling-metadata.json" ||
            lower.endsWith(".version")
        ) {
            return AssetCategory.APK_CORE
        }

        // Native ABI libs & C/C++
        if (ext in nativeCppExts || (lower.startsWith("lib/") && ext == "so")) {
            return AssetCategory.NATIVE_CPP
        }

        // Explicit Animation files or paths
        if (ext in animExts ||
            ((ext == "xml" || ext == "json") &&
                (lower.contains("/anim/") || lower.contains("/animator/") || lower.contains("/lottie/") || lower.contains("/spine/") || lower.contains("/motion/")))
        ) {
            return AssetCategory.ANIMATIONS
        }

        // Colors, Materials & Shaders
        if (ext in shaderColorExts ||
            fileName == "colors.xml" ||
            fileName == "color.xml" ||
            fileName == "themes.xml" ||
            fileName == "styles.xml" ||
            lower.contains("/color/") ||
            lower.contains("/shaders/") ||
            lower.contains("/materials/")
        ) {
            return AssetCategory.COLORS_SHADERS
        }

        // Web assets
        if (ext in webExts) {
            return AssetCategory.WEB_ASSETS
        }

        // 3D models & game object bundles
        if (ext in model3dExts ||
            (lower.contains("assets/bin/data/") && ext.isEmpty()) ||
            lower.contains("/models/") ||
            lower.contains("/prefabs/") ||
            lower.contains("/vehicles/") ||
            lower.contains("/trucks/") ||
            lower.contains("/cars/")
        ) {
            return AssetCategory.VEHICLES_3D_MODELS
        }

        // Graphics / Images
        if (ext in imageExts) {
            return AssetCategory.GRAPHICS_IMAGES
        }

        // Audio / Video
        if (ext in mediaExts) {
            return AssetCategory.AUDIO_VIDEO
        }

        // Fonts
        if (ext in fontExts) {
            return AssetCategory.FONTS
        }

        // App Code & Game Scripts
        if (ext in scriptCodeExts || ext == "dex") {
            return AssetCategory.APP_CODE_SCRIPTS
        }

        // Configs & structured data
        if (ext in dataExts) {
            return AssetCategory.CONFIGS_DATA
        }

        return AssetCategory.OTHER
    }

    /**
     * Computes a clean subfolder inside the category folder so related files
     * (like trucks, cars, ABIs, UI textures, or levels) stay neatly grouped.
     */
    fun subFolderFor(entryPath: String, category: AssetCategory): String {
        val lower = entryPath.lowercase(Locale.US).replace('\\', '/')
        val fileName = lower.substringAfterLast('/')
        return when (category) {
            AssetCategory.NATIVE_CPP -> {
                val abi = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86").firstOrNull { lower.contains("/$it/") || lower.startsWith("lib/$it/") }
                abi ?: "sources"
            }
            AssetCategory.VEHICLES_3D_MODELS -> when {
                vehicleKeywords.any { fileName.contains(it) || lower.contains("/$it") } -> "vehicles_trucks"
                characterKeywords.any { fileName.contains(it) } -> "characters"
                weaponKeywords.any { fileName.contains(it) } -> "weapons_props"
                mapKeywords.any { fileName.contains(it) } -> "maps_environment"
                else -> "general_models"
            }
            AssetCategory.GRAPHICS_IMAGES -> when {
                vehicleKeywords.any { fileName.contains(it) || lower.contains("/$it") } -> "vehicles_textures"
                uiKeywords.any { fileName.contains(it) || lower.contains(it) } -> "ui_icons"
                endKeywords.any { fileName.contains(it) } -> "ending_screens"
                mapKeywords.any { fileName.contains(it) } -> "environment"
                lower.contains("mipmap") -> "app_icons"
                else -> "sprites_textures"
            }
            AssetCategory.COLORS_SHADERS -> when {
                lower.endsWith(".xml") -> "color_palettes"
                lower.endsWith(".mat") || lower.endsWith(".material") || lower.endsWith(".mtl") -> "materials"
                else -> "shaders"
            }
            AssetCategory.AUDIO_VIDEO -> when {
                lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv") || lower.endsWith(".avi") || lower.endsWith(".mov") || lower.endsWith(".3gp") -> "video_cutscenes"
                else -> "audio_sfx"
            }
            AssetCategory.WEB_ASSETS -> when {
                lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".xhtml") -> "html"
                lower.endsWith(".css") || lower.endsWith(".scss") || lower.endsWith(".less") -> "css"
                lower.endsWith(".wasm") || lower.endsWith(".wat") -> "wasm"
                else -> "javascript"
            }
            else -> ""
        }
    }

    /**
     * Detects game-domain keyword tags found in entry path for instant overview chips.
     */
    fun detectTags(entryPath: String): Set<String> {
        val lower = entryPath.lowercase(Locale.US).replace('\\', '/')
        val tags = mutableSetOf<String>()
        if (vehicleKeywords.any { lower.contains(it) }) tags.add("Vehicles & Trucks")
        if (animKeywords.any { lower.contains(it) }) tags.add("Animations")
        if (colorKeywords.any { lower.contains(it) }) tags.add("Colors & Shaders")
        if (characterKeywords.any { lower.contains(it) }) tags.add("Characters")
        if (weaponKeywords.any { lower.contains(it) }) tags.add("Weapons & Items")
        if (mapKeywords.any { lower.contains(it) }) tags.add("Maps & Roads")
        if (uiKeywords.any { lower.contains(it) }) tags.add("UI / HUD")
        if (endKeywords.any { lower.contains(it) }) tags.add("End / Victory")
        return tags
    }

    fun isNestedArchive(entryPath: String): Boolean {
        val lower = entryPath.lowercase(Locale.US)
        return lower.endsWith(".apk") || lower.endsWith(".obb") || lower.endsWith(".apks")
    }
}

object GameEngineDetector {
    fun detect(entryPaths: Set<String>, abis: Set<String>): String {
        val hasUnity = entryPaths.any {
            it.contains("libunity.so") || it.contains("libil2cpp.so") || it.contains("assets/bin/data/")
        }
        if (hasUnity) {
            return if (entryPaths.any { it.contains("libil2cpp.so") }) {
                "Unity Engine (IL2CPP)"
            } else {
                "Unity Engine (Mono)"
            }
        }
        val hasUnreal = entryPaths.any {
            it.contains("libue4.so") || it.contains("libunreal.so") || it.endsWith(".pak")
        }
        if (hasUnreal) return "Unreal Engine"

        val hasGodot = entryPaths.any {
            it.contains("libgodot_android.so") || it.endsWith(".pck")
        }
        if (hasGodot) return "Godot Engine"

        val hasCocos = entryPaths.any {
            it.contains("libcocos2d") || it.contains("libcocos.so")
        }
        if (hasCocos) return "Cocos2d / Cocos Creator"

        val hasLibGdx = entryPaths.any { it.contains("libgdx") }
        if (hasLibGdx) return "LibGDX"

        val hasFlutter = entryPaths.any { it.contains("libflutter.so") || it.contains("flutter_assets/") }
        if (hasFlutter) return "Flutter"

        val hasReactNative = entryPaths.any { it.contains("assets/index.android.bundle") || it.contains("libhermes.so") }
        if (hasReactNative) return "React Native"

        val hasWebGame = entryPaths.any {
            (it.startsWith("assets/www/") || it.startsWith("assets/public/") || it.startsWith("assets/")) &&
                it.endsWith(".html")
        }
        if (hasWebGame) return "HTML5 / WebView Game"

        val hasDex = entryPaths.any { it.endsWith(".dex") }
        if (hasDex && abis.isNotEmpty()) return "Native Android + C/C++ (NDK)"
        if (hasDex) return "Native Android (Java / Kotlin)"
        return "ZIP / Game Resource Archive"
    }
}
