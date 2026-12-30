@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.ui

@JsFun("(key) => { try { return localStorage.getItem(key) !== null; } catch (e) { return false; } }")
private external fun hasSetting(key: String): Boolean
@JsFun("(key) => { try { return localStorage.getItem(key); } catch (e) { return null; } }")
private external fun readSetting(key: String): String?
@JsFun("(key, value) => { try { localStorage.setItem(key, value); } catch (e) {} }")
private external fun writeSetting(key: String, value: String)

/** Private windows often refuse localStorage. The visit still works; nothing is kept. */
@JsFun(
    """() => {
        try {
            const key = "__hearthcase_store__";
            localStorage.setItem(key, "1");
            localStorage.removeItem(key);
            return true;
        } catch (e) {
            return false;
        }
    }"""
)
external fun browserCanStore(): Boolean

class BrowserLibrarySettings : LibrarySettings {
    override fun has(key: String): Boolean = hasSetting(key)
    override fun boolean(key: String, fallback: Boolean): Boolean = if (has(key)) readSetting(key) == "true" else fallback
    override fun string(key: String): String? = readSetting(key)
    override fun putBoolean(key: String, value: Boolean) = writeSetting(key, value.toString())
    override fun putString(key: String, value: String) = writeSetting(key, value)
}
