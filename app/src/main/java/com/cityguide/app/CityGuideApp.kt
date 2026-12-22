package com.cityguide.app

import android.app.Application
import androidx.room.Room
import com.cityguide.app.data.LocalDatabase
import com.cityguide.app.data.LocationTracker
import com.cityguide.app.data.Repository
import com.cityguide.app.data.Session
import com.cityguide.app.data.createCityGuideApi
import com.cityguide.app.data.createNominatimApi
import org.osmdroid.config.Configuration

/** Created once when the app starts. Holds the objects that all screens share. */
class CityGuideApp : Application() {

    lateinit var repository: Repository
        private set
    lateinit var locationTracker: LocationTracker
        private set

    override fun onCreate() {
        super.onCreate()
        // The OpenStreetMap tile server wants to know which app is downloading.
        Configuration.getInstance().userAgentValue = packageName

        val session = Session(this)
        val database = Room.databaseBuilder(this, LocalDatabase::class.java, "cityguide.db").build()
        repository = Repository(
            context = this,
            api = createCityGuideApi(session),
            nominatim = createNominatimApi(),
            favoriteDao = database.favorites(),
            session = session,
        )
        locationTracker = LocationTracker(this)
    }
}
