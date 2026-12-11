package ir.amiraligrr.motionx.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.model.PremiumState
import ir.amiraligrr.motionx.core.model.ProjectCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.entitlementStore: DataStore<Preferences> by preferencesDataStore(name = "entitlements")

/**
 * Central entitlement store. UI never trusts a boolean; the active state is derived
 * from the verified purchase record and its expiry, including a grace period. Billing
 * providers write here only after verification.
 */
interface EntitlementRepository {
    val premiumState: Flow<PremiumState>
    val isPremium: Flow<Boolean>
    suspend fun update(state: PremiumState)
    suspend fun clear()
}

@Singleton
class DefaultEntitlementRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : EntitlementRepository {

    override val premiumState: Flow<PremiumState> = context.entitlementStore.data.map { prefs ->
        prefs[Key.PREMIUM]
            ?.let { raw -> runCatching { ProjectCodec.json.decodeFromString(PremiumState.serializer(), raw) }.getOrNull() }
            ?: PremiumState()
    }

    override val isPremium: Flow<Boolean> = premiumState.map { it.isActive() }

    override suspend fun update(state: PremiumState) {
        context.entitlementStore.edit {
            it[Key.PREMIUM] = ProjectCodec.json.encodeToString(PremiumState.serializer(), state)
        }
    }

    override suspend fun clear() {
        context.entitlementStore.edit { it.remove(Key.PREMIUM) }
    }

    private object Key {
        val PREMIUM = stringPreferencesKey("premium_state")
    }
}

fun PremiumState.isActive(now: Long = System.currentTimeMillis()): Boolean {
    if (!active) return false
    if (expiresAtMs <= 0L) return true
    return expiresAtMs > now || isInGracePeriod
}
