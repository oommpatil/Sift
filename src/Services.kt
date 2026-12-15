package com.sift.assist

import android.content.Intent
import android.os.Bundle
import android.service.voice.*
import android.speech.RecognitionService

class AssistService : VoiceInteractionService() {
    override fun onCreate() { super.onCreate(); installLogger(applicationContext) }
}

class SessionService : VoiceInteractionSessionService() {
    override fun onCreate() { super.onCreate(); installLogger(applicationContext) }
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = Session(this)
}

// Android requires a recognizer to be declared; dictation itself uses Vosk.
class StubRecognizer : RecognitionService() {
    override fun onStartListening(intent: Intent, callback: Callback) {}
    override fun onCancel(callback: Callback) {}
    override fun onStopListening(callback: Callback) {}
}
