package dev.yuyuyuyuyu.djmini

import android.app.Application
import dev.yuyuyuyuyu.djmini.support.PlayTipShop
import dev.yuyuyuyuyu.djmini.support.TipShop

class DjMiniApplication : Application() {
    var newTipShop: () -> TipShop = { PlayTipShop(context = this) }
}
