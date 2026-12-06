package com.wbcw.launcher

import android.app.Application
import com.wbcw.launcher.data.Apps
import com.wbcw.launcher.data.Store

class WbcwApp : Application() {
    val store: Store by lazy { Store(this) }
    val apps: Apps by lazy { Apps(this, store) }
}
