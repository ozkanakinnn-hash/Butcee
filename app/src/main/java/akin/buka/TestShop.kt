package akin.buka

import akin.buka.platform.Shop
import akin.buka.platform.ShopListener

/** Yalnızca deneme APK'sında: "satın al" para almadan açar. Play yayınından önce gerçek Play Billing yazılacak; release sürümde mağaza yoktur. */
class TestShop : Shop {
  private var listener: ShopListener? = null
  override fun start(listener: ShopListener) { this.listener = listener; refresh() }
  override fun refresh() { listener?.onPrice("DENEME") }
  override fun buy() { listener?.onOwned() }
  override fun restore() { listener?.onOwned() }
}
