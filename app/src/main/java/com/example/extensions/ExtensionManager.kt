package com.example.extensions

import com.example.data.ReaderExtensionEntity
import org.json.JSONArray
import org.json.JSONObject

data class ExtensionValidationResult(
    val valid: Boolean,
    val extension: ReaderExtensionEntity? = null,
    val error: String? = null
)

/**
 * Safe declarative Reader Extension Manager.
 *
 * Security invariants:
 * - Never executes imported JAR, DEX, APK, or native .so code.
 * - Accepts only declarative JSON manifests mapping file extensions to built-in rendering engines.
 * - Rejects malformed manifests, unsafe IDs/path traversal, and unknown engine types.
 */
object ExtensionManager {
    private val allowedEngines = setOf(
        "TEXT_CODE", "MARKDOWN", "TABLE_CSV", "KEY_VALUE", "BINARY_INSPECTOR", "IMAGE", "ARCHIVE"
    )
    private val safeIdRegex = Regex("^[a-zA-Z0-9._-]{3,64}$")
    private val safeExtRegex = Regex("^[a-zA-Z0-9]{1,12}$")

    fun parseAndValidateManifest(rawJson: String): ExtensionValidationResult {
        return runCatching {
            if (rawJson.length > 128_000) {
                return ExtensionValidationResult(false, error = "Manifest exceeds 128 KB safety limit.")
            }
            val obj = JSONObject(rawJson)
            val id = obj.optString("id", "").trim()
            if (!safeIdRegex.matches(id)) {
                return ExtensionValidationResult(false, error = "Invalid extension ID. Use 3–64 alphanumeric/dot/dash chars.")
            }
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) {
                return ExtensionValidationResult(false, error = "Missing required field: name.")
            }
            val version = obj.optString("version", "1.0.0").trim()
            val description = obj.optString("description", "Declarative format extension").trim()
            val engineType = obj.optString("engineType", "TEXT_CODE").uppercase().trim()
            if (engineType !in allowedEngines) {
                return ExtensionValidationResult(
                    false,
                    error = "Unsupported engineType '$engineType'. New native parser engines require a signed APK update or separate reader app."
                )
            }

            val extArray = obj.optJSONArray("extensions") ?: JSONArray()
            val extensions = mutableListOf<String>()
            for (i in 0 until extArray.length()) {
                val e = extArray.optString(i, "").trim().lowercase().trimStart('.')
                if (safeExtRegex.matches(e)) extensions.add(e)
            }
            if (extensions.isEmpty()) {
                return ExtensionValidationResult(false, error = "Manifest must declare at least one safe file extension.")
            }

            val mimeArray = obj.optJSONArray("mimeTypes") ?: JSONArray()
            val mimes = (0 until mimeArray.length()).mapNotNull { mimeArray.optString(it).takeIf(String::isNotBlank) }

            val kwArray = obj.optJSONArray("syntaxKeywords") ?: JSONArray()
            val keywords = (0 until kwArray.length()).mapNotNull { kwArray.optString(it).takeIf(String::isNotBlank) }

            val permArray = obj.optJSONArray("permissions") ?: JSONArray()
            val permissions = (0 until permArray.length()).mapNotNull { permArray.optString(it).takeIf(String::isNotBlank) }
                .ifEmpty { listOf("READ_ONLY") }

            // Strictly block executable/network capability declarations
            if (permissions.any { it.uppercase().contains("EXEC") || it.uppercase().contains("NETWORK") || it.uppercase().contains("DYNAMIC") }) {
                return ExtensionValidationResult(
                    false,
                    error = "Blocked: extensions cannot request dynamic code execution or network permissions."
                )
            }

            val maxSizeKb = obj.optInt("maxFileSizeKb", 1024).coerceIn(64, 4096)
            val compatibility = obj.optString("compatibility", "Sonic DPI >= 1.0")
            val commentPrefix = obj.optString("commentPrefix", "//").take(4)

            ExtensionValidationResult(
                valid = true,
                extension = ReaderExtensionEntity(
                    id = id,
                    name = name,
                    version = version,
                    description = description,
                    supportedExtensionsCsv = extensions.joinToString(","),
                    mimeTypesCsv = mimes.joinToString(",").ifBlank { "text/plain" },
                    engineType = engineType,
                    syntaxKeywordsCsv = keywords.joinToString(","),
                    commentPrefix = commentPrefix,
                    maxFileSizeKb = maxSizeKb,
                    permissionsCsv = permissions.joinToString(","),
                    compatibility = compatibility,
                    isEnabled = true,
                    installedAt = System.currentTimeMillis(),
                    manifestRawJson = obj.toString(2)
                )
            )
        }.getOrElse { ex ->
            ExtensionValidationResult(false, error = "Malformed JSON manifest: ${ex.message}")
        }
    }

    val builtInCatalog: List<ReaderExtensionEntity> = listOf(
        ReaderExtensionEntity(
            id = "ext.glsl.shader",
            name = "GLSL & Vulkan Shader Pack",
            version = "1.0.0",
            description = "Syntax highlighting for .glsl, .vert, .frag, .shader files via built-in code engine.",
            supportedExtensionsCsv = "glsl,vert,frag,shader",
            mimeTypesCsv = "text/plain",
            engineType = "TEXT_CODE",
            syntaxKeywordsCsv = "vec2,vec3,vec4,mat4,uniform,varying,in,out,void,float,int,return,if,else,for,gl_Position,gl_FragColor",
            commentPrefix = "//",
            maxFileSizeKb = 1024,
            permissionsCsv = "READ_ONLY",
            compatibility = "Sonic DPI >= 1.0",
            isEnabled = true,
            manifestRawJson = """{"id":"ext.glsl.shader","name":"GLSL & Vulkan Shader Pack","version":"1.0.0","engineType":"TEXT_CODE","extensions":["glsl","vert","frag","shader"]}"""
        ),
        ReaderExtensionEntity(
            id = "ext.config.extended",
            name = "Extended Config & Env Pack",
            version = "1.0.0",
            description = "Declarative reader definition for .env, .rc, .build, .rules, and .pro files.",
            supportedExtensionsCsv = "rc,build,rules,pro,lst,map",
            mimeTypesCsv = "text/plain",
            engineType = "TEXT_CODE",
            syntaxKeywordsCsv = "keep,dontwarn,allow,match,service,export,import,set,on,off",
            commentPrefix = "#",
            maxFileSizeKb = 1024,
            permissionsCsv = "READ_ONLY",
            compatibility = "Sonic DPI >= 1.0",
            isEnabled = true,
            manifestRawJson = """{"id":"ext.config.extended","name":"Extended Config & Env Pack","version":"1.0.0","engineType":"TEXT_CODE","extensions":["rc","build","rules","pro","lst","map"]}"""
        ),
        ReaderExtensionEntity(
            id = "ext.data.ssv",
            name = "Pipe / Semicolon Table Pack",
            version = "1.0.0",
            description = "Opens .psv and .dat tabular exports inside the structured spreadsheet table viewer.",
            supportedExtensionsCsv = "psv,tbl",
            mimeTypesCsv = "text/csv",
            engineType = "TABLE_CSV",
            maxFileSizeKb = 1024,
            permissionsCsv = "READ_ONLY",
            compatibility = "Sonic DPI >= 1.0",
            isEnabled = true,
            manifestRawJson = """{"id":"ext.data.ssv","name":"Pipe / Semicolon Table Pack","version":"1.0.0","engineType":"TABLE_CSV","extensions":["psv","tbl"]}"""
        ),
        ReaderExtensionEntity(
            id = "ext.notes.rst",
            name = "Documentation & Notes Pack",
            version = "1.0.0",
            description = "Routes .rst, .adoc, and .nfo files through the Markdown readable previewer.",
            supportedExtensionsCsv = "rst,adoc,nfo",
            mimeTypesCsv = "text/markdown",
            engineType = "MARKDOWN",
            maxFileSizeKb = 1024,
            permissionsCsv = "READ_ONLY",
            compatibility = "Sonic DPI >= 1.0",
            isEnabled = true,
            manifestRawJson = """{"id":"ext.notes.rst","name":"Documentation & Notes Pack","version":"1.0.0","engineType":"MARKDOWN","extensions":["rst","adoc","nfo"]}"""
        ),
        ReaderExtensionEntity(
            id = "ext.bin.firmware",
            name = "Firmware & ROM Header Inspector",
            version = "1.0.0",
            description = "Safe hex/ASCII inspection profile for .bin, .img, .so, .elf, .rom, and .dat dumps.",
            supportedExtensionsCsv = "bin,img,so,elf,rom,dat,db,sqlite",
            mimeTypesCsv = "application/octet-stream",
            engineType = "BINARY_INSPECTOR",
            maxFileSizeKb = 512,
            permissionsCsv = "READ_ONLY",
            compatibility = "Sonic DPI >= 1.0",
            isEnabled = true,
            manifestRawJson = """{"id":"ext.bin.firmware","name":"Firmware & ROM Header Inspector","version":"1.0.0","engineType":"BINARY_INSPECTOR","extensions":["bin","img","so","elf","rom","dat","db","sqlite"]}"""
        )
    )
}
