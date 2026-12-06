package com.siyan.shenyu.yuheng

import android.app.Application
import com.siyan.shenyu.yuheng.data.IconLoader

class YHApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    /** 系统换主题/换图标包后需要丢弃图标缓存，重新向 PackageManager 取 */
    fun invalidateIcons() = IconLoader.clear()

    companion object {
        lateinit var instance: YHApplication
            private set
    }
}
