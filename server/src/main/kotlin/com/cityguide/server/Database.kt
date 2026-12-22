package com.cityguide.server

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * A small wrapper around the SQLite database.
 *
 * SQLite keeps the whole database in one file, so there is nothing to install.
 * All SQL values are passed as "?" parameters and never glued into the SQL text,
 * which protects the server against SQL injection.
 */
class Database(file: File) {

    private val connection: Connection

    init {
        file.absoluteFile.parentFile.mkdirs()
        connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
        // SQLite does not check foreign keys unless we ask for it.
        update("PRAGMA foreign_keys = ON")
        createTables()
    }

    private fun createTables() {
        update(
            """CREATE TABLE IF NOT EXISTS users (
                id            INTEGER PRIMARY KEY AUTOINCREMENT,
                username      TEXT NOT NULL UNIQUE COLLATE NOCASE,
                password_hash TEXT NOT NULL
            )"""
        )
        update(
            """CREATE TABLE IF NOT EXISTS places (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                owner_id    INTEGER NOT NULL REFERENCES users(id),
                name        TEXT NOT NULL,
                category    TEXT NOT NULL,
                description TEXT NOT NULL,
                address     TEXT NOT NULL,
                hours       TEXT NOT NULL,
                event_date  TEXT,
                lat         REAL NOT NULL,
                lng         REAL NOT NULL
            )"""
        )
        // ON DELETE CASCADE: when a place is deleted, its photos, reviews and favourites go too.
        update(
            """CREATE TABLE IF NOT EXISTS photos (
                id        INTEGER PRIMARY KEY AUTOINCREMENT,
                place_id  INTEGER NOT NULL REFERENCES places(id) ON DELETE CASCADE,
                file_name TEXT NOT NULL
            )"""
        )
        // UNIQUE(place_id, user_id): one user can have only one review for a place.
        update(
            """CREATE TABLE IF NOT EXISTS reviews (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                place_id   INTEGER NOT NULL REFERENCES places(id) ON DELETE CASCADE,
                user_id    INTEGER NOT NULL REFERENCES users(id),
                rating     INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
                comment    TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                UNIQUE (place_id, user_id)
            )"""
        )
        // Many-to-many table: which user saved which place.
        update(
            """CREATE TABLE IF NOT EXISTS favorites (
                user_id  INTEGER NOT NULL REFERENCES users(id),
                place_id INTEGER NOT NULL REFERENCES places(id) ON DELETE CASCADE,
                PRIMARY KEY (user_id, place_id)
            )"""
        )
    }

    // @Synchronized: requests can arrive at the same time, but only one may use the connection.

    /** Runs a SELECT and converts every row with [mapRow]. */
    @Synchronized
    fun <T> query(sql: String, vararg args: Any?, mapRow: (ResultSet) -> T): List<T> =
        connection.prepareStatement(sql).use { statement ->
            statement.bind(args)
            val rows = statement.executeQuery()
            buildList { while (rows.next()) add(mapRow(rows)) }
        }

    /** Runs an INSERT, UPDATE or DELETE and returns how many rows changed. */
    @Synchronized
    fun update(sql: String, vararg args: Any?): Int =
        connection.prepareStatement(sql).use { statement ->
            statement.bind(args)
            statement.executeUpdate()
        }

    /** Runs an INSERT and returns the id of the new row. */
    @Synchronized
    fun insert(sql: String, vararg args: Any?): Int {
        update(sql, *args)
        return query("SELECT last_insert_rowid()") { it.getInt(1) }.first()
    }

    private fun PreparedStatement.bind(args: Array<out Any?>) {
        args.forEachIndexed { index, value -> setObject(index + 1, value) } // JDBC counts from 1
    }

    fun close() = connection.close()
}
