package com.example

import android.app.Application
import com.example.data.SwiftDropRepository
import com.example.data.db.SwiftDropDatabase
import com.example.data.firebase.AdministratorRepository
import com.example.data.firebase.AuthManager
import com.example.data.firebase.ConnectivityObserver
import com.example.data.firebase.DeliveryRiderRepository
import com.example.data.firebase.FirestoreDataSource
import com.example.data.firebase.ProfileImageStore
import com.example.data.firebase.RestaurantOwnerRepository
import com.example.data.firebase.SyncManager
import com.google.firebase.FirebaseApp

class SwiftDropApp : Application() {
    val database: SwiftDropDatabase by lazy {
        SwiftDropDatabase.getInstance(this)
    }

    private val connectivityDelegate = lazy { ConnectivityObserver(this) }
    val connectivityObserver: ConnectivityObserver by connectivityDelegate

    private val authDelegate = lazy {
        ensureFirebaseInitialized()
        AuthManager(this)
    }
    val authManager: AuthManager by authDelegate

    val firestoreDataSource: FirestoreDataSource by lazy {
        ensureFirebaseInitialized()
        FirestoreDataSource(this)
    }

    val profileImageStore: ProfileImageStore by lazy {
        ProfileImageStore(this)
    }

    val restaurantOwnerRepository: RestaurantOwnerRepository by lazy {
        RestaurantOwnerRepository(
            firestoreDataSource = firestoreDataSource,
            imageStore = profileImageStore,
        )
    }

    val deliveryRiderRepository: DeliveryRiderRepository by lazy {
        DeliveryRiderRepository(
            firestoreDataSource = firestoreDataSource,
        )
    }

    val administratorRepository: AdministratorRepository by lazy {
        AdministratorRepository(
            firestoreDataSource = firestoreDataSource,
        )
    }

    val syncManager: SyncManager by lazy {
        SyncManager(
            dao = database.swiftDropDao(),
            firestore = firestoreDataSource,
            connectivityObserver = connectivityObserver,
        )
    }

    val repository: SwiftDropRepository by lazy {
        SwiftDropRepository(
            dao = database.swiftDropDao(),
            firestore = firestoreDataSource,
            syncManager = syncManager,
            profileImageStore = profileImageStore,
        )
    }

    private fun ensureFirebaseInitialized() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        if (connectivityDelegate.isInitialized()) connectivityDelegate.value.unregister()
        if (authDelegate.isInitialized()) authDelegate.value.cleanup()
    }
}
