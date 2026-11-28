package com.out.androidtvremote.utils

import androidx.lifecycle.MutableLiveData
import com.connectsdk.device.ConnectableDevice

object Constant {
    var deviceIP: String? = ""
    var connectableDevice: ConnectableDevice? = null
    var isConnected = MutableLiveData<Boolean>(false)
    val remoteConnected = MutableLiveData<Boolean>(false)
    var connectedDeviceName = MutableLiveData<String>("FireTV Remote")
    const val FT_CONNECTED_DEVICE_IP = "FT_CONNECTED_DEVICE_IP"
    const val FT_CONNECTED_DEVICE_TOKEN = "FT_CONNECTED_DEVICE_TOKEN"
}
