package com.app.iamhere

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.os.Build
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import android.telephony.SmsManager

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val sharedPref = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            val allowedNumbers = sharedPref.getStringSet(Constants.ALLOWED_NUMBERS_KEY, emptySet())

            if (allowedNumbers.isNullOrEmpty()) {
                return
            }

            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (sms in messages) {
                val messageBody = sms.messageBody
                val senderNumber = sms.displayOriginatingAddress

                val isNumberAllowed = allowedNumbers.any { allowedNumber ->
                    PhoneNumberUtils.compare(context, senderNumber, allowedNumber)
                }

                if (isNumberAllowed && messageBody.trim().equals(Constants.TRIGGER_PHRASE, ignoreCase = true)) {
                    fetchLocationAndReply(context, senderNumber)
                }
            }
        }
    }

    private fun fetchLocationAndReply(context: Context, phoneNumber: String) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        try {
            // Use the simpler getLastKnownLocation logic
            val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

            if (location != null) {
                val msg = "Phone found! Location: https://maps.google.com/?q=${location.latitude},${location.longitude}"
                sendSms(context, phoneNumber, msg)
            } else {
                sendSms(context, phoneNumber, "Could not get a location fix.")
            }
        } catch (e: SecurityException) {
            sendSms(context, phoneNumber, "Location permission not granted.")
        }
    }

    private fun sendSms(context: Context, phoneNumber: String, message: String) {
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
