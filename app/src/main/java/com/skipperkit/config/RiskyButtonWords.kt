package com.skipperkit.config

/**
 * Labels suggesting a payment or destructive action. One definition for every
 * guardrail: the teach flow demands an explicit acknowledgement before saving
 * such a button, and imported buttons matching it always arrive disabled.
 */
val RISKY_BUTTON_REGEX =
    Regex("(?i)\\b(pay|buy|purchase|order|confirm|subscribe|delete|remove|send|transfer|checkout)\\b")
