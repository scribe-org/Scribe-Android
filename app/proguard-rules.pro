# SPDX-License-Identifier: GPL-3.0-or-later

-keepclasseswithmembernames class * {
    native <methods>;
}

-keep class be.scri.inputmethod.keyboard.** { *; }
-keep class be.scri.inputmethod.latin.** { *; }
-keep class be.scri.latin.** { *; }

# WorkManager looks these classes up by name. Keep their constructors.
-keep class be.scri.helpers.dataupdate.DataUpdateCheckWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class be.scri.helpers.dataupdate.DataDownloadWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
