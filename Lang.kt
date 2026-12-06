package com.aigaming.agent

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object Lang {
    fun wrap(c: Context): Context {
        val code = Store.lang(c)
        if (code == "system") return c
        val loc = Locale(code)
        Locale.setDefault(loc)
        val cfg = Configuration(c.resources.configuration)
        cfg.setLocale(loc)
        cfg.setLayoutDirection(loc)
        return c.createConfigurationContext(cfg)
    }
}
