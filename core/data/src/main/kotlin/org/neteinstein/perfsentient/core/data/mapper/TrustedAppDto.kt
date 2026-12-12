package org.neteinstein.perfsentient.core.data.mapper

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.TrustedApp

@Serializable
internal data class TrustedAppDto(val packageName: String, val label: String)

private val trustedAppsSerializer = ListSerializer(TrustedAppDto.serializer())

internal fun List<TrustedApp>.toTrustedAppsJson(): String =
    reportJson.encodeToString(trustedAppsSerializer, map { TrustedAppDto(it.packageName, it.label) })

/** Corrupt or missing data reads as an empty allowlist instead of crashing. */
internal fun String?.toTrustedApps(): List<TrustedApp> {
    if (isNullOrBlank()) return emptyList()
    return runCatching { reportJson.decodeFromString(trustedAppsSerializer, this) }
        .getOrDefault(emptyList())
        .filter { it.packageName.isNotBlank() }
        .map { TrustedApp(it.packageName, it.label) }
}

@Serializable
internal data class IgnoredBehaviorDto(val packageName: String, val label: String, val type: String)

private val ignoredBehaviorsSerializer = ListSerializer(IgnoredBehaviorDto.serializer())

internal fun List<IgnoredBehavior>.toIgnoredBehaviorsJson(): String =
    reportJson.encodeToString(ignoredBehaviorsSerializer, map { IgnoredBehaviorDto(it.packageName, it.label, it.type.name) })

/** Corrupt or missing data reads as nothing ignored; behaviours this version does not know are dropped. */
internal fun String?.toIgnoredBehaviors(): List<IgnoredBehavior> {
    if (isNullOrBlank()) return emptyList()
    return runCatching { reportJson.decodeFromString(ignoredBehaviorsSerializer, this) }
        .getOrDefault(emptyList())
        .mapNotNull { dto ->
            val type = BehaviorType.entries.firstOrNull { it.name == dto.type } ?: return@mapNotNull null
            IgnoredBehavior(dto.packageName, dto.label, type).takeIf { dto.packageName.isNotBlank() }
        }
}
