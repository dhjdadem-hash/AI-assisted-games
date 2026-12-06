package com.aigaming.agent

fun Skill.labelRes(): Int = when (this) {
    Skill.BEGINNER -> R.string.sk_beginner
    Skill.CASUAL -> R.string.sk_casual
    Skill.INTERMEDIATE -> R.string.sk_intermediate
    Skill.ADVANCED -> R.string.sk_advanced
    Skill.PROFESSIONAL -> R.string.sk_professional
    Skill.ELITE -> R.string.sk_elite
    Skill.MASTER -> R.string.sk_master
}

fun Personality.labelRes(): Int = when (this) {
    Personality.AGGRESSIVE -> R.string.ps_aggressive
    Personality.DEFENSIVE -> R.string.ps_defensive
    Personality.BALANCED -> R.string.ps_balanced
    Personality.TACTICAL -> R.string.ps_tactical
    Personality.ADAPTIVE -> R.string.ps_adaptive
    Personality.CREATIVE -> R.string.ps_creative
}
