package io.github.cigizeta.alfiere.core.store

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

/** The store in the app's private database directory, created or migrated as needed. */
fun androidStore(context: Context): Store =
    Store(AndroidSqliteDriver(AlfiereDatabase.Schema, context.applicationContext, "alfiere.db"))
