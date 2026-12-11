package com.bioengine.app.di

import android.content.Context
import com.bioengine.app.adapters.AndroidAmbientLightProvider
import com.bioengine.app.adapters.AndroidClock
import com.bioengine.app.adapters.AndroidNotificationScheduler
import com.bioengine.app.adapters.AndroidUsageStatsProvider
import com.bioengine.app.db.AndroidSqlDatabase
import com.bioengine.core.db.BioEngineRepository
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.db.SqlDatabase
import com.bioengine.core.engine.BioEngineCoordinator
import com.bioengine.core.ports.AmbientLightProvider
import com.bioengine.core.ports.Clock
import com.bioengine.core.ports.NotificationScheduler
import com.bioengine.core.ports.ScreenUsageProvider

/**
 * Manual Dependency Injection container for BioEngine (no Hilt/Dagger).
 */
class AppContainer(
    val sqlDatabase: SqlDatabase,
    val clock: Clock,
    val screenUsageProvider: ScreenUsageProvider,
    val ambientLightProvider: AmbientLightProvider,
    val notificationScheduler: NotificationScheduler
) {
    val repository: BioEngineRepository = BioEngineRepository(sqlDatabase)
    val coordinator: BioEngineCoordinator = BioEngineCoordinator(
        repository = repository,
        clock = clock,
        screenUsageProvider = screenUsageProvider,
        ambientLightProvider = ambientLightProvider,
        notificationScheduler = notificationScheduler
    )

    companion object {
        fun createDefault(context: Context): AppContainer {
            val appCtx = context.applicationContext
            val db = AndroidSqlDatabase(appCtx)
            SchemaV1.initialize(db)
            return AppContainer(
                sqlDatabase = db,
                clock = AndroidClock(),
                screenUsageProvider = AndroidUsageStatsProvider(appCtx),
                ambientLightProvider = AndroidAmbientLightProvider(appCtx),
                notificationScheduler = AndroidNotificationScheduler(appCtx)
            )
        }
    }
}
