package io.github.rushiranpise.spenmod.settings

/**
 * One foreground-app override used by [SpenAction.DYNAMIC].
 *
 * A rule only overrides the gestures it actually stores; every other gesture keeps its global
 * action. That makes it possible to change one gesture for one app without having to spell out
 * the other four. DYNAMIC is not a valid rule action: a rule that resolves to another rule would
 * recurse. STOCK is allowed for gestures that have a stock behavior (single press, hold +
 * double-tap) and means "use Samsung's behavior in this app".
 */
data class DynamicRule(
    val packageName: String,
    val actions: Map<Gesture, SpenAction>,
) {
    /** Null means "no override here; use the global action for this gesture". */
    fun action(gesture: Gesture): SpenAction? = actions[gesture]

    fun encode(): String {
        val encoded = actions.entries
            .filter { it.value != SpenAction.DYNAMIC }
            .joinToString("|") { "${it.key.keyPrefix}=${it.value.id}" }
        return if (encoded.isEmpty()) packageName else "$packageName|$encoded"
    }

    companion object {
        fun decode(value: String): DynamicRule? {
            val parts = value.split('|')
            if (parts.isEmpty() || parts[0].isBlank()) return null
            val packageName = parts[0]
            val actions = mutableMapOf<Gesture, SpenAction>()

            if (parts.size in 2..3 && parts.drop(1).none { it.contains('=') }) {
                // Rules saved before 1.0.7 stored one action (2 parts) or one action per
                // gesture (3 parts). Apply those to the two gestures that existed then.
                val single = SpenAction.fromId(parts[1])
                val hold = if (parts.size == 3) SpenAction.fromId(parts[2]) else single
                if (single != SpenAction.DYNAMIC) actions[Gesture.SINGLE] = single
                if (hold != SpenAction.DYNAMIC) actions[Gesture.DOUBLE] = hold
            } else {
                for (part in parts.drop(1)) {
                    val separator = part.indexOf('=')
                    if (separator <= 0 || separator == part.lastIndex) continue
                    val gesture = Gesture.entries.firstOrNull {
                        it.keyPrefix == part.substring(0, separator)
                    } ?: continue
                    val action = SpenAction.fromId(part.substring(separator + 1))
                    if (action == SpenAction.DYNAMIC) continue
                    actions[gesture] = if (!gesture.supportsStock && action == SpenAction.STOCK) {
                        SpenAction.NONE
                    } else {
                        action
                    }
                }
            }

            if (actions.isEmpty()) return null
            return DynamicRule(packageName, actions)
        }
    }
}
