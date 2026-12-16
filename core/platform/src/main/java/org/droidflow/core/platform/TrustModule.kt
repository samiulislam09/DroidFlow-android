package org.droidflow.core.platform

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

private val Context.trustStore by preferencesDataStore("trust")

@Module
@InstallIn(SingletonComponent::class)
object TrustModule {
    @Provides
    fun storage(app: Application): TrustStorage = object : TrustStorage {
        private val record = stringPreferencesKey("mac.v1")

        override suspend fun read(): String? = app.trustStore.data.first()[record]

        override suspend fun write(value: String?) {
            app.trustStore.edit { preferences ->
                if (value == null) preferences.remove(record) else preferences[record] = value
            }
        }
    }
}
