package io.github.cigizeta.porreca.core.store

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

/** The store in the app's private database directory, created or migrated as needed. */
fun androidStore(context: Context): Store =
    Store(AndroidSqliteDriver(PorrecaDatabase.Schema, context.applicationContext, "porreca.db"))
