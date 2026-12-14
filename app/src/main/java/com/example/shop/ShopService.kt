package com.example.shop

import com.example.data.GameRepository
import com.example.model.GameCatalog
import com.example.model.GemPack

/**
 * Result of executing a gem pack purchase through [ShopService].
 */
sealed class PurchaseOutcome {
    data class Success(
        val pack: GemPack,
        val newGemBalance: Int
    ) : PurchaseOutcome()

    data class Failure(val reason: String) : PurchaseOutcome()
}

/**
 * Isolated store/billing boundary for Gem Pack purchases.
 * Currently backed by [MockShopService] for local testing; replace with a
 * Google Play Billing implementation without changing UI or ViewModel callers.
 */
interface ShopService {
    fun getGemPacksSortedByPrice(): List<GemPack>
    fun getProductById(productId: String): GemPack?
    suspend fun purchaseGemPack(productId: String): PurchaseOutcome
}

class MockShopService(
    private val repository: GameRepository
) : ShopService {

    override fun getGemPacksSortedByPrice(): List<GemPack> =
        GameCatalog.gemPacks.sortedBy { it.priceCents }

    override fun getProductById(productId: String): GemPack? =
        GameCatalog.gemPacks.firstOrNull { it.id == productId }

    override suspend fun purchaseGemPack(productId: String): PurchaseOutcome {
        val pack = getProductById(productId)
            ?: return PurchaseOutcome.Failure("Unknown product ID: $productId")

        val updatedBalance = repository.purchaseMockGemPack(
            productId = pack.id,
            gemsAmount = pack.gems,
            priceDisplay = pack.displayPrice
        ) ?: return PurchaseOutcome.Failure("Unable to update local player profile")

        return PurchaseOutcome.Success(
            pack = pack,
            newGemBalance = updatedBalance
        )
    }
}
