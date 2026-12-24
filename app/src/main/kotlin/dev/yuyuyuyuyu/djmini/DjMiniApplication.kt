package dev.yuyuyuyuyu.djmini

import android.app.Application
import dev.yuyuyuyuyu.djmini.tip.PlayTipShop
import dev.yuyuyuyuyu.djmini.tip.TipShop

class DjMiniApplication : Application() {
    var newTipShop: () -> TipShop = { PlayTipShop(context = this) }
}
