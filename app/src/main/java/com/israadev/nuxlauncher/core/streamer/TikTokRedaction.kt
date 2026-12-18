package com.israadev.nuxlauncher.core.streamer

/**
 * Che sessionId/cookie khỏi chuỗi log/chia sẻ. Chỉ dùng cho debug text, KHÔNG dùng để lưu credential.
 */
internal fun redactSession(text: String): String {
    if (text.isBlank()) return text
    var out = text
    // cookie/sessionid=VALUE (dừng ở ; khoảng trắng hoặc &)
    out = out.replace(Regex("(?i)(session[_-]?id\\s*=\\s*)([^\\s;,&]+)")) { m ->
        "${m.groupValues[1]}[REDACTED]"
    }
    // sessionId: VALUE / "sessionId":"VALUE"
    out = out.replace(Regex("(?i)(\"?session[_-]?id\"?\\s*[:=]\\s*\"?)([^\"\\s;,&]+)")) { m ->
        "${m.groupValues[1]}[REDACTED]"
    }
    // generic cookie=... pair that may carry session
    out = out.replace(Regex("(?i)(cookie\\s*=\\s*)([^\\n]+)")) { m ->
        val value = m.groupValues[2]
        val redactedValue = value.replace(Regex("(?i)(sessionid=)([^\\s;,&]+)")) { p ->
            "${p.groupValues[1]}[REDACTED]"
        }
        "${m.groupValues[1]}$redactedValue"
    }
    return out
}
