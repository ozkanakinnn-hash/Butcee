package akin.buka.platform

enum class ShopNote { CANCELLED, WAITING, NOTHING, FAILED }

/** Mağaza köprüsü: iPhone'da Swift (StoreKit 2) uygular. Tek ürün vardır: Tam Sürüm, tek ödeme. Çağrılar ana iş parçacığındadır. */
interface Shop {
  /** Dinlemeye başlar; ürünün fiyatını ve daha önce alınıp alınmadığını bildirir. */
  fun start(listener: ShopListener)
  fun refresh()
  fun buy()
  fun restore()
}
interface ShopListener {
  fun onPrice(price: String)
  fun onOwned()
  /** İşlem satın alma olmadan bitti. */
  fun onEnded(note: ShopNote)
}
