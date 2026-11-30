package pe.punto.widgets

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/** Plugins instalados y permisos concedidos a cada uno. */
object PluginStore {
    private val cache = HashMap<String, Plugin>()

    private fun folder(ctx: Context) = File(ctx.filesDir, "plugins").apply { mkdirs() }

    /** lee como máximo el tamaño permitido */
    fun read(input: InputStream): String {
        val buffer = ByteArray(PluginRules.MAX_BYTES + 1)
        var size = 0
        while (size < buffer.size) {
            val n = input.read(buffer, size, buffer.size - size)
            if (n < 0) break
            size += n
        }
        if (size > PluginRules.MAX_BYTES) throw PluginError("El archivo supera los 64 KB")
        return String(buffer, 0, size, Charsets.UTF_8).removePrefix("﻿")
    }

    fun parse(text: String): Plugin = try {
        PluginRules.parse(map(JSONObject(text)))
    } catch (e: org.json.JSONException) {
        throw PluginError("No es un JSON válido: ${e.message}")
    }

    private fun map(o: JSONObject): Map<String, Any?> = o.keys().asSequence().associateWith { value(o.get(it)) }

    private fun value(v: Any?): Any? = when (v) {
        is JSONObject -> map(v)
        is JSONArray -> (0 until v.length()).map { value(v.get(it)) }
        JSONObject.NULL -> null
        else -> v
    }

    fun get(ctx: Context, id: String): Plugin? {
        cache[id]?.let { return it }
        val file = File(folder(ctx), "$id.json")
        if (!file.exists()) return null
        return try {
            parse(file.readText()).also { cache[id] = it }
        } catch (e: Exception) {
            null
        }
    }

    fun all(ctx: Context): List<Plugin> = folder(ctx).listFiles().orEmpty()
        .mapNotNull { get(ctx, it.name.removeSuffix(".json")) }
        .sortedBy { it.name.lowercase() }

    /** [text] ya validado como [plugin]; al instalar se conceden los permisos que declara */
    fun install(ctx: Context, plugin: Plugin, text: String) {
        File(folder(ctx), "${plugin.id}.json").writeText(text)
        cache[plugin.id] = plugin
        Store.prefs(ctx).edit().putStringSet("grants_${plugin.id}", plugin.permissions.map { it.key }.toSet()).apply()
    }

    fun delete(ctx: Context, id: String) {
        File(folder(ctx), "$id.json").delete()
        cache.remove(id)
        Store.prefs(ctx).edit().remove("grants_$id").apply()
    }

    fun granted(ctx: Context, plugin: Plugin): Set<Permission> {
        val keys = Store.prefs(ctx).getStringSet("grants_${plugin.id}", null).orEmpty()
        return plugin.permissions.filter { it.key in keys }.toSet()
    }

    fun grant(ctx: Context, plugin: Plugin, permission: Permission, allowed: Boolean) {
        val keys = granted(ctx, plugin).map { it.key }.toMutableSet()
        if (allowed) keys.add(permission.key) else keys.remove(permission.key)
        Store.prefs(ctx).edit().putStringSet("grants_${plugin.id}", keys).apply()
    }

    fun examples(ctx: Context): List<Pair<Plugin, String>> = ctx.assets.list("plugins").orEmpty().mapNotNull { file ->
        try {
            val text = ctx.assets.open("plugins/$file").use { read(it) }
            parse(text) to text
        } catch (e: Exception) {
            null
        }
    }
}
