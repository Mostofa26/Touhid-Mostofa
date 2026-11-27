package com.example.ui

/**
 * Clean bilingual UI labels (Bengali default + English toggle) tailored for mothers and caregivers.
 */
data class MomCareStrings(val isBn: Boolean) {
    val appName = "MomCare Reminder"
    val tagline = if (isBn) "স্মার্ট ওষুধ ও মাতৃত্বকালীন যত্ন রিমাইন্ডার" else "Smart Medicine & Pregnancy Care Reminder"

    // Navigation
    val navHome = if (isBn) "হোম" else "Home"
    val navMedicines = if (isBn) "ওষুধ" else "Medicines"
    val navAnc = if (isBn) "ANC যত্ন" else "ANC Care"
    val navHistory = if (isBn) "ইতিহাস" else "History"
    val navProfile = if (isBn) "প্রোফাইল" else "Profile"

    // Empty states
    val emptyMedicines = if (isBn) "এখনো কোনো ওষুধের সময়সূচি যোগ করা হয়নি।" else "No medicine schedules added yet."
    val emptyDevice = if (isBn) "কোনো ডিভাইস সংযুক্ত নেই।" else "No ESP32 device paired yet."
    val emptyHistory = if (isBn) "এখনো কোনো ওষুধ গ্রহণের ইতিহাস পাওয়া যায়নি।" else "No medicine intake history recorded yet."
    val emptyAnc = if (isBn) "এখনো কোনো এএনসি (ANC) তথ্য যোগ করা হয়নি।" else "No ANC pregnancy care profile configured yet."
    val emptyNotifications = if (isBn) "এখনো কোনো নোটিফিকেশন নেই।" else "No notifications yet."
    val emptySyncLogs = if (isBn) "এখনো কোনো সিঙ্ক লগ রেকর্ড হয়নি।" else "No synchronization logs yet."

    // Common Actions
    val save = if (isBn) "সংরক্ষণ করুন" else "Save"
    val cancel = if (isBn) "বাতিল" else "Cancel"
    val edit = if (isBn) "সম্পাদনা" else "Edit"
    val delete = if (isBn) "মুছে ফেলুন" else "Delete"
    val syncNow = if (isBn) "ESP32 সিঙ্ক করুন" else "Sync with ESP32"
    val connected = if (isBn) "সংযুক্ত" else "Connected"
    val disconnected = if (isBn) "সংযুক্ত নয়" else "Disconnected"
}
