package com.example.guardian

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.network.SpcMembershipApiFactory
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.guardianDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sky_travel_guardian_offline_kit"
)

private data class StoredSavedPlace(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val countryCode: String = "VN",
    val type: String = "hotel",
    val notes: String = "",
    val lat: Double? = null,
    val lng: Double? = null
)

private data class StoredOfflinePhrase(
    val id: String = "",
    val category: String = "Travel",
    val englishText: String = "",
    val translatedText: String = "",
    val languageCode: String = "en",
    val languageName: String = "English",
    val pronunciationHint: String = ""
)

private data class StoredTrustedContact(
    val contactId: String = "",
    val name: String = "",
    val relationship: String = "Family",
    val phoneNumber: String = "",
    val email: String = "",
    val contactUid: String = "",
    val approvedForLocation: Boolean = false,
    val approvedForSos: Boolean = true
)

/**
 * Local persistent DataStore backing the Offline Safety Kit, consent defaults
 * (location sharing disabled by default), saved hotels/meeting points, offline
 * survival phrases, blocked users, and local safety audit entries.
 */
class OfflineSafetyKitStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.guardianDataStore)

    private object Keys {
        val SELECTED_COUNTRY = stringPreferencesKey("selected_country_code")
        val SAVED_PLACES_JSON = stringPreferencesKey("saved_places_json")
        val SAVED_PHRASES_JSON = stringPreferencesKey("saved_phrases_json")
        val TRUSTED_CONTACTS_JSON = stringPreferencesKey("trusted_contacts_json")
        val BLOCKED_USERS_JSON = stringPreferencesKey("blocked_users_json")
        val LOCAL_AUDIT_JSON = stringPreferencesKey("local_audit_json")
        val LOCATION_SHARING_CONSENT = booleanPreferencesKey("location_sharing_consent")
        val SOS_LOCATION_CONSENT = booleanPreferencesKey("sos_location_consent")
        val AGE_VERIFIED_ADULT = booleanPreferencesKey("age_verified_adult")
        val MINOR_SAFETY_RESTRICTED = booleanPreferencesKey("minor_safety_restricted")
        val LAST_SYNCED_MILLIS = longPreferencesKey("last_synced_millis")
    }

    private val moshi = SpcMembershipApiFactory.sharedMoshi
    private val placesAdapter = moshi.adapter<List<StoredSavedPlace>>(
        Types.newParameterizedType(List::class.java, StoredSavedPlace::class.java)
    )
    private val phrasesAdapter = moshi.adapter<List<StoredOfflinePhrase>>(
        Types.newParameterizedType(List::class.java, StoredOfflinePhrase::class.java)
    )
    private val contactsAdapter = moshi.adapter<List<StoredTrustedContact>>(
        Types.newParameterizedType(List::class.java, StoredTrustedContact::class.java)
    )
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    val state: Flow<OfflineSafetyKitState> = dataStore.data.map { prefs ->
        val places = parsePlaces(prefs[Keys.SAVED_PLACES_JSON])
            ?: VerifiedEmergencyCatalog.defaultSavedPlaces
        val phrases = parsePhrases(prefs[Keys.SAVED_PHRASES_JSON])
            ?: VerifiedEmergencyCatalog.defaultOfflinePhrases
        val contacts = parseContacts(prefs[Keys.TRUSTED_CONTACTS_JSON])
        val blocked = parseStringSet(prefs[Keys.BLOCKED_USERS_JSON])
        val audits = parseStringList(prefs[Keys.LOCAL_AUDIT_JSON])
        val country = prefs[Keys.SELECTED_COUNTRY] ?: "VN"

        OfflineSafetyKitState(
            selectedCountryCode = country,
            savedPlaces = places,
            savedPhrases = phrases,
            trustedContacts = contacts,
            blockedUserIds = blocked,
            consent = GuardianConsentSettings(
                // Location sharing MUST be disabled by default
                locationSharingConsent = prefs[Keys.LOCATION_SHARING_CONSENT] ?: false,
                sosLocationConsent = prefs[Keys.SOS_LOCATION_CONSENT] ?: true,
                ageVerifiedAdult = prefs[Keys.AGE_VERIFIED_ADULT] ?: true,
                minorSafetyRestricted = prefs[Keys.MINOR_SAFETY_RESTRICTED] ?: false,
                preferredCountryCode = country
            ),
            localAuditEntries = audits,
            lastSyncedEpochMillis = prefs[Keys.LAST_SYNCED_MILLIS] ?: 0L
        )
    }

    suspend fun setSelectedCountry(countryCode: String) {
        val clean = countryCode.trim().uppercase().ifBlank { "VN" }
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_COUNTRY] = clean
            prefs[Keys.LAST_SYNCED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun savePlace(place: SavedPlace) {
        dataStore.edit { prefs ->
            val current = (parsePlaces(prefs[Keys.SAVED_PLACES_JSON])
                ?: VerifiedEmergencyCatalog.defaultSavedPlaces).toMutableList()
            current.removeAll { it.id == place.id }
            current.add(0, place)
            prefs[Keys.SAVED_PLACES_JSON] = serializePlaces(current)
            prefs[Keys.LAST_SYNCED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun deletePlace(placeId: String) {
        dataStore.edit { prefs ->
            val current = (parsePlaces(prefs[Keys.SAVED_PLACES_JSON])
                ?: VerifiedEmergencyCatalog.defaultSavedPlaces).filterNot { it.id == placeId }
            prefs[Keys.SAVED_PLACES_JSON] = serializePlaces(current)
        }
    }

    suspend fun savePhrase(phrase: OfflineSurvivalPhrase) {
        dataStore.edit { prefs ->
            val current = (parsePhrases(prefs[Keys.SAVED_PHRASES_JSON])
                ?: VerifiedEmergencyCatalog.defaultOfflinePhrases).toMutableList()
            current.removeAll { it.id == phrase.id }
            current.add(0, phrase)
            prefs[Keys.SAVED_PHRASES_JSON] = serializePhrases(current)
            prefs[Keys.LAST_SYNCED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun deletePhrase(phraseId: String) {
        dataStore.edit { prefs ->
            val current = (parsePhrases(prefs[Keys.SAVED_PHRASES_JSON])
                ?: VerifiedEmergencyCatalog.defaultOfflinePhrases).filterNot { it.id == phraseId }
            prefs[Keys.SAVED_PHRASES_JSON] = serializePhrases(current)
        }
    }

    suspend fun saveTrustedContact(contact: TrustedContact) {
        dataStore.edit { prefs ->
            val current = parseContacts(prefs[Keys.TRUSTED_CONTACTS_JSON]).toMutableList()
            current.removeAll { it.contactId == contact.contactId }
            current.add(0, contact)
            prefs[Keys.TRUSTED_CONTACTS_JSON] = serializeContacts(current)
            prefs[Keys.LAST_SYNCED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun removeTrustedContact(contactId: String) {
        dataStore.edit { prefs ->
            val current = parseContacts(prefs[Keys.TRUSTED_CONTACTS_JSON])
                .filterNot { it.contactId == contactId }
            prefs[Keys.TRUSTED_CONTACTS_JSON] = serializeContacts(current)
        }
    }

    suspend fun updateConsent(consent: GuardianConsentSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.LOCATION_SHARING_CONSENT] = consent.locationSharingConsent
            prefs[Keys.SOS_LOCATION_CONSENT] = consent.sosLocationConsent
            prefs[Keys.AGE_VERIFIED_ADULT] = consent.ageVerifiedAdult
            prefs[Keys.MINOR_SAFETY_RESTRICTED] = consent.minorSafetyRestricted
            prefs[Keys.SELECTED_COUNTRY] = consent.preferredCountryCode
            prefs[Keys.LAST_SYNCED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun blockUser(userId: String) {
        if (userId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseStringSet(prefs[Keys.BLOCKED_USERS_JSON]).toMutableSet()
            current.add(userId)
            prefs[Keys.BLOCKED_USERS_JSON] = stringListAdapter.toJson(current.toList())
        }
    }

    suspend fun unblockUser(userId: String) {
        dataStore.edit { prefs ->
            val current = parseStringSet(prefs[Keys.BLOCKED_USERS_JSON]).toMutableSet()
            current.remove(userId)
            prefs[Keys.BLOCKED_USERS_JSON] = stringListAdapter.toJson(current.toList())
        }
    }

    suspend fun appendLocalAudit(summary: String) {
        dataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.LOCAL_AUDIT_JSON]).toMutableList()
            current.add(0, summary.take(260))
            prefs[Keys.LOCAL_AUDIT_JSON] = stringListAdapter.toJson(current.take(50))
        }
    }

    // --- MOSHI SERIALIZATION HELPERS ---

    private fun serializePlaces(places: List<SavedPlace>): String =
        placesAdapter.toJson(
            places.map { p ->
                StoredSavedPlace(
                    id = p.id,
                    name = p.name,
                    address = p.address,
                    countryCode = p.countryCode,
                    type = p.type.key,
                    notes = p.notes,
                    lat = p.latitude,
                    lng = p.longitude
                )
            }
        )

    private fun parsePlaces(raw: String?): List<SavedPlace>? {
        if (raw == null) return null
        return runCatching {
            placesAdapter.fromJson(raw)?.map { obj ->
                SavedPlace(
                    id = obj.id,
                    name = obj.name,
                    address = obj.address,
                    countryCode = obj.countryCode.ifBlank { "VN" },
                    type = SavedPlaceType.fromKey(obj.type),
                    notes = obj.notes,
                    latitude = obj.lat,
                    longitude = obj.lng
                )
            }
        }.getOrNull()
    }

    private fun serializePhrases(phrases: List<OfflineSurvivalPhrase>): String =
        phrasesAdapter.toJson(
            phrases.map { p ->
                StoredOfflinePhrase(
                    id = p.id,
                    category = p.category,
                    englishText = p.englishText,
                    translatedText = p.translatedText,
                    languageCode = p.languageCode,
                    languageName = p.languageName,
                    pronunciationHint = p.pronunciationHint
                )
            }
        )

    private fun parsePhrases(raw: String?): List<OfflineSurvivalPhrase>? {
        if (raw == null) return null
        return runCatching {
            phrasesAdapter.fromJson(raw)?.map { obj ->
                OfflineSurvivalPhrase(
                    id = obj.id,
                    category = obj.category.ifBlank { "Travel" },
                    englishText = obj.englishText,
                    translatedText = obj.translatedText,
                    languageCode = obj.languageCode.ifBlank { "en" },
                    languageName = obj.languageName.ifBlank { "English" },
                    pronunciationHint = obj.pronunciationHint
                )
            }
        }.getOrNull()
    }

    private fun serializeContacts(contacts: List<TrustedContact>): String =
        contactsAdapter.toJson(
            contacts.map { c ->
                StoredTrustedContact(
                    contactId = c.contactId,
                    name = c.name,
                    relationship = c.relationship,
                    phoneNumber = c.phoneNumber,
                    email = c.email,
                    contactUid = c.contactUid,
                    approvedForLocation = c.approvedForLocation,
                    approvedForSos = c.approvedForSos
                )
            }
        )

    private fun parseContacts(raw: String?): List<TrustedContact> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            contactsAdapter.fromJson(raw)?.map { obj ->
                TrustedContact(
                    id = obj.contactId,
                    contactId = obj.contactId,
                    name = obj.name,
                    relationship = obj.relationship.ifBlank { "Family" },
                    phoneNumber = obj.phoneNumber,
                    email = obj.email,
                    contactUid = obj.contactUid,
                    approvedForLocation = obj.approvedForLocation,
                    approvedForSos = obj.approvedForSos
                )
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun parseStringSet(raw: String?): Set<String> = parseStringList(raw).toSet()

    private fun parseStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            stringListAdapter.fromJson(raw)?.filter { it.isNotBlank() }.orEmpty()
        }.getOrDefault(emptyList())
    }
}
