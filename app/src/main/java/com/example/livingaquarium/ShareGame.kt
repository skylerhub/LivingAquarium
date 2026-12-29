package com.example.livingaquarium

/** Stage one: the native share sheet, with no account, contact permission,
 * install tracking or claimable currency. Enable the URL only after the
 * real listing has been published and verified. */
object ShareGame {
    // Intentionally empty until the owner provides the live store URL.
    const val STORE_URL=""
    fun message():String {
        val intro="Come relax with me in Living Aquarium! Raise colorful fish, decorate your own tank, and watch them swim on your Android live wallpaper."
        return if(STORE_URL.isNotBlank())"$intro\n$STORE_URL" else "$intro\nLiving Aquarium is currently in testing. Ask me about the game!"
    }
}
