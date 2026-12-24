package com.aqua.groove.data.remote

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Lenient JSON parsing utilities for Netease Cloud Music responses.
 * Uses last-key-wins semantics on duplicate keys (e.g., Netease's duplicate `"alias"` key
 * in `/api/search/get`) so Android and JVM unit tests behave identically.
 */
object LenientJson {

    fun parseObject(raw: String): JSONObject {
        val tokener = JSONTokener(raw)
        return readObject(tokener)
    }

    fun toHttps(url: String): String = when {
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> url
    }

    private fun readValue(tokener: JSONTokener): Any {
        val c = tokener.nextClean()
        tokener.back()
        return when (c) {
            '{' -> readObject(tokener)
            '[' -> readArray(tokener)
            else -> tokener.nextValue()
        }
    }

    private fun readObject(tokener: JSONTokener): JSONObject {
        val obj = JSONObject()
        if (tokener.nextClean() != '{') throw tokener.syntaxError("Expected '{'")
        while (true) {
            when (val c = tokener.nextClean()) {
                '\u0000' -> throw tokener.syntaxError("Unterminated object")
                '}' -> return obj
                else -> {
                    tokener.back()
                    val key = tokener.nextValue().toString()
                    if (tokener.nextClean() != ':') throw tokener.syntaxError("Expected ':' after $key")
                    obj.put(key, readValue(tokener))
                    when (tokener.nextClean()) {
                        ',', ';' -> {
                            if (tokener.nextClean() == '}') return obj
                            tokener.back()
                        }
                        '}' -> return obj
                        else -> throw tokener.syntaxError("Expected ',' or '}'")
                    }
                }
            }
        }
    }

    private fun readArray(tokener: JSONTokener): JSONArray {
        val arr = JSONArray()
        if (tokener.nextClean() != '[') throw tokener.syntaxError("Expected '['")
        if (tokener.nextClean() == ']') return arr
        tokener.back()
        while (true) {
            if (tokener.nextClean() == ',') {
                tokener.back()
                arr.put(JSONObject.NULL)
            } else {
                tokener.back()
                arr.put(readValue(tokener))
            }
            when (tokener.nextClean()) {
                ',' -> {
                    if (tokener.nextClean() == ']') return arr
                    tokener.back()
                }
                ']' -> return arr
                else -> throw tokener.syntaxError("Expected ',' or ']'")
            }
        }
    }
}
