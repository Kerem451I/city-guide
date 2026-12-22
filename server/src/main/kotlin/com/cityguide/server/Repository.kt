package com.cityguide.server

import org.mindrot.jbcrypt.BCrypt
import java.sql.ResultSet

/** All SQL queries of the server are here, so the routes stay short and readable. */
class Repository(private val db: Database) {

    // ---------- Users ----------

    fun userExists(userId: Int): Boolean =
        db.query("SELECT 1 FROM users WHERE id = ?", userId) { true }.isNotEmpty()

    /** Creates a user and returns the id, or null when the username is already taken. */
    fun createUser(username: String, password: String): Int? {
        val taken = db.query("SELECT 1 FROM users WHERE username = ?", username) { true }.isNotEmpty()
        if (taken) return null
        // We never store the real password, only its BCrypt hash.
        val hash = BCrypt.hashpw(password, BCrypt.gensalt())
        return db.insert("INSERT INTO users (username, password_hash) VALUES (?, ?)", username, hash)
    }

    /** Returns (id, username) when the password is correct, otherwise null. */
    fun checkLogin(username: String, password: String): Pair<Int, String>? {
        val (id, name, hash) = db.query(
            "SELECT id, username, password_hash FROM users WHERE username = ?", username
        ) { Triple(it.getInt("id"), it.getString("username"), it.getString("password_hash")) }
            .firstOrNull() ?: return null
        return if (BCrypt.checkpw(password, hash)) id to name else null
    }

    // ---------- Places ----------

    // The average rating is calculated by SQL each time, so it is always up to date.
    private val selectPlace = """
        SELECT p.*, u.username AS owner_name,
               (SELECT COALESCE(AVG(rating), 0) FROM reviews WHERE place_id = p.id) AS average_rating,
               (SELECT COUNT(*) FROM reviews WHERE place_id = p.id) AS review_count
        FROM places p JOIN users u ON u.id = p.owner_id
    """

    fun allPlaces(): List<Place> = db.query("$selectPlace ORDER BY p.id", mapRow = ::toPlace)

    fun place(id: Int): Place? =
        db.query("$selectPlace WHERE p.id = ?", id, mapRow = ::toPlace).firstOrNull()

    fun createPlace(ownerId: Int, input: PlaceInput): Int {
        val id = db.insert(
            """INSERT INTO places (owner_id, name, category, description, address, hours, event_date, lat, lng)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            ownerId, input.name.trim(), input.category, input.description.trim(), input.address.trim(),
            input.hours.trim(), input.eventDate, input.lat, input.lng
        )
        savePhotos(id, input.photos)
        return id
    }

    fun updatePlace(id: Int, input: PlaceInput) {
        db.update(
            """UPDATE places SET name = ?, category = ?, description = ?, address = ?, hours = ?,
               event_date = ?, lat = ?, lng = ? WHERE id = ?""",
            input.name.trim(), input.category, input.description.trim(), input.address.trim(),
            input.hours.trim(), input.eventDate, input.lat, input.lng, id
        )
        db.update("DELETE FROM photos WHERE place_id = ?", id)
        savePhotos(id, input.photos)
    }

    fun deletePlace(id: Int) = db.update("DELETE FROM places WHERE id = ?", id)

    private fun savePhotos(placeId: Int, photos: List<String>) = photos.forEach {
        db.update("INSERT INTO photos (place_id, file_name) VALUES (?, ?)", placeId, it)
    }

    /** Converts one database row to a [Place] object. */
    private fun toPlace(row: ResultSet): Place {
        val id = row.getInt("id")
        return Place(
            id = id,
            name = row.getString("name"),
            category = row.getString("category"),
            description = row.getString("description"),
            address = row.getString("address"),
            hours = row.getString("hours"),
            eventDate = row.getString("event_date"),
            lat = row.getDouble("lat"),
            lng = row.getDouble("lng"),
            ownerId = row.getInt("owner_id"),
            ownerName = row.getString("owner_name"),
            averageRating = row.getDouble("average_rating"),
            reviewCount = row.getInt("review_count"),
            photos = db.query("SELECT file_name FROM photos WHERE place_id = ? ORDER BY id", id) {
                it.getString("file_name")
            },
        )
    }

    // ---------- Reviews ----------

    fun reviews(placeId: Int): List<Review> = db.query(
        """SELECT r.*, u.username FROM reviews r JOIN users u ON u.id = r.user_id
           WHERE r.place_id = ? ORDER BY r.created_at DESC, r.id DESC""", placeId
    ) {
        Review(
            id = it.getInt("id"),
            placeId = it.getInt("place_id"),
            username = it.getString("username"),
            rating = it.getInt("rating"),
            comment = it.getString("comment"),
            createdAt = it.getString("created_at"),
        )
    }

    /** Adds a review. If the user already reviewed this place, the old review is replaced. */
    fun saveReview(placeId: Int, userId: Int, input: ReviewInput) {
        db.update(
            """INSERT INTO reviews (place_id, user_id, rating, comment) VALUES (?, ?, ?, ?)
               ON CONFLICT (place_id, user_id) DO UPDATE SET
               rating = excluded.rating, comment = excluded.comment, created_at = CURRENT_TIMESTAMP""",
            placeId, userId, input.rating, input.comment.trim()
        )
    }

    // ---------- Favourites ----------

    fun favorites(userId: Int): List<Place> = db.query(
        "$selectPlace JOIN favorites f ON f.place_id = p.id WHERE f.user_id = ? ORDER BY p.name",
        userId, mapRow = ::toPlace
    )

    fun addFavorite(userId: Int, placeId: Int) =
        db.update("INSERT OR IGNORE INTO favorites (user_id, place_id) VALUES (?, ?)", userId, placeId)

    fun removeFavorite(userId: Int, placeId: Int) =
        db.update("DELETE FROM favorites WHERE user_id = ? AND place_id = ?", userId, placeId)
}
