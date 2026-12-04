package com.mahee.assistant.speech

/**
 * Turns the user's voice into text.
 *
 * This is an interface (same idea as a Java interface): it only says WHAT
 * can be done, not HOW. Today the "how" is Android's SpeechRecognizer
 * (see AndroidSpeechInput). Later we could swap in another engine without
 * changing the screen code.
 */
interface SpeechInput {

    /** Start listening. Results come back through [listener]. */
    fun startListening(listener: Listener)

    /** Stop listening early (the user tapped the button again). */
    fun stopListening()

    /** Free the microphone when the screen closes. */
    fun destroy()

    /** Callbacks, like a Java listener interface. */
    interface Listener {
        /** Words heard so far, while the user is still speaking. */
        fun onPartialText(text: String)

        /** Final text after the user stops speaking. */
        fun onResult(text: String)

        /** Something went wrong; [message] is friendly text to show the user. */
        fun onError(message: String)
    }
}
