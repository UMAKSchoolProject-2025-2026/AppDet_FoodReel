package com.example.foodreel.auth

object SessionManager {
    //Dude its insane, objects are up the whole app lifetime
    //tas any class can access it directly
    //via SessionManager.currentUser

    var currentUser: User? = null
    // nullable because at app start no one is logged in yet
    // User? means it can be a User or null

    val isLoggedIn: Boolean
        get() = currentUser != null
    // get() means this is computed on the fly every time you read it
    // so SessionManager.isLoggedIn always reflects the current state

    fun setUser(user: User) {
        currentUser = user
        // called by AuthRepository after a successful sign in or sign up
    }

    fun getUserId(): String? {
        return currentUser?.id
        // the ?. means "if currentUser is not null, return its id,
        // otherwise return null"
        // ReelRepository and WatchHistory will call this to know
        // whose data to fetch or write
    }

    fun clear() {
        currentUser = null
        // called on sign out — wipes the session so the app
        // treats the user as logged out immediately
    }
}