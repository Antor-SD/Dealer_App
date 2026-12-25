package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class NewMemoItemInput(
    val productId: String,
    val brand: String,
    val modelName: String,
    val variant: String,
    val unitBuyPrice: Long,
    val unitSellPrice: Long,
    val quantity: Long,
)

data class CreateMemoRequest(
    val existingCustomerId: String?,
    val customerName: String,
    val customerShopName: String,
    val customerPhone: String,
    val customerAddress: String,
    val items: List<NewMemoItemInput>,
    val discount: Long,
    val commissionPercent: Double = 0.0,
    val paidAmount: Long,
    val note: String,
    val memoNumber: String,
)

class DealerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("ব্যবহারকারীকে আগে Google দিয়ে সাইন ইন করতে হবে।")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        uid: String,
        subcollection: String,
        mapper: (DocumentSnapshot) -> T?,
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .snapshots()
                .map { query -> query.documents.mapNotNull(mapper) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<DealerProfile> = flow {
        val path = "users/$uid/profile/info"
        emitAll(
            userDoc(uid).collection("profile").document("info")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DealerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: DealerProfile()
                    } else {
                        DealerProfile()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProducts(uid: String): Flow<List<Product>> =
        observeCollection(uid, "products") { doc ->
            doc.toObject(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
            .map { list -> list.sortedWith(compareBy({ it.brand.lowercase() }, { it.modelName.lowercase() })) }
            .flowOn(Dispatchers.Default)

    fun observeCustomers(uid: String): Flow<List<Customer>> =
        observeCollection(uid, "customers") { doc ->
            doc.toObject(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
            .map { list -> list.sortedWith(compareByDescending<Customer> { it.totalDue }.thenBy { it.name.lowercase() }) }
            .flowOn(Dispatchers.Default)

    fun observeMemos(uid: String): Flow<List<Memo>> =
        observeCollection(uid, "memos") { doc ->
            doc.toObject(Memo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .flowOn(Dispatchers.Default)

    fun observePayments(uid: String): Flow<List<DuePayment>> =
        observeCollection(uid, "payments") { doc ->
            doc.toObject(DuePayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .flowOn(Dispatchers.Default)

    fun observePriceHistory(uid: String, productId: String): Flow<List<PriceHistoryEntry>> = flow {
        val path = "users/$uid/products/$productId/priceHistory"
        emitAll(
            userDoc(uid).collection("products").document(productId)
                .collection("priceHistory")
                .snapshots()
                .map { query ->
                    query.toObjects(PriceHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    fun observeStockLogs(uid: String, productId: String): Flow<List<StockLogEntry>> = flow {
        val path = "users/$uid/products/$productId/stockLogs"
        emitAll(
            userDoc(uid).collection("products").document(productId)
                .collection("stockLogs")
                .snapshots()
                .map { query ->
                    query.toObjects(StockLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveProfile(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/profile/info"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim()
            require(cleanShop.length in 1..80) { "দোকানের নাম ১ থেকে ৮০ অক্ষরের মধ্যে হতে হবে।" }
            val ref = userDoc(uid).collection("profile").document("info")
            path = ref.path
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(
                    mapOf(
                        "shopName" to cleanShop,
                        "ownerName" to ownerName.trim().take(80),
                        "phone" to phone.trim().take(24),
                        "address" to address.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "shopName" to cleanShop,
                        "ownerName" to ownerName.trim().take(80),
                        "phone" to phone.trim().take(24),
                        "address" to address.trim().take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addProduct(
        brand: String,
        modelName: String,
        variant: String,
        buyPrice: Long,
        sellPrice: Long,
        stockQty: Long,
        lowStockThreshold: Long,
    ): Result<Unit> {
        var path = "users/unauthenticated/products"
        return try {
            val uid = requireUserId()
            val cleanBrand = brand.trim()
            val cleanModel = modelName.trim()
            require(cleanBrand.length in 1..40) { "ব্র্যান্ডের নাম লিখুন (সর্বোচ্চ ৪০ অক্ষর)।" }
            require(cleanModel.length in 1..80) { "মডেলের নাম লিখুন (সর্বোচ্চ ৮০ অক্ষর)।" }
            require(buyPrice in 0..10_000_000) { "সঠিক ক্রয়মূল্য লিখুন।" }
            require(sellPrice in 0..10_000_000) { "সঠিক বিক্রয়মূল্য লিখুন।" }
            require(stockQty in 0..100_000) { "সঠিক স্টক সংখ্যা লিখুন।" }
            require(lowStockThreshold in 0..10_000) { "সঠিক লো-স্টক সীমা লিখুন।" }

            val col = userDoc(uid).collection("products")
            val docRef = col.document()
            path = docRef.path
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "brand" to cleanBrand,
                    "modelName" to cleanModel,
                    "variant" to variant.trim().take(50),
                    "buyPrice" to buyPrice,
                    "sellPrice" to sellPrice,
                    "stockQty" to stockQty,
                    "lowStockThreshold" to lowStockThreshold,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Log initial price & stock
            val priceHistRef = docRef.collection("priceHistory").document()
            batch.set(
                priceHistRef,
                mapOf(
                    "productId" to docRef.id,
                    "oldBuyPrice" to buyPrice,
                    "newBuyPrice" to buyPrice,
                    "oldSellPrice" to sellPrice,
                    "newSellPrice" to sellPrice,
                    "reason" to "প্রাথমিক দাম সেট করা হয়েছে",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (stockQty > 0L) {
                val stockLogRef = docRef.collection("stockLogs").document()
                batch.set(
                    stockLogRef,
                    mapOf(
                        "productId" to docRef.id,
                        "deltaQty" to stockQty,
                        "previousQty" to 0L,
                        "newQty" to stockQty,
                        "note" to "প্রাথমিক স্টক যোগ",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductInfo(
        productId: String,
        brand: String,
        modelName: String,
        variant: String,
        lowStockThreshold: Long,
    ): Result<Unit> {
        var path = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "পণ্যটি পাওয়া যায়নি।" }
            require(brand.trim().length in 1..40) { "ব্র্যান্ডের নাম লিখুন।" }
            require(modelName.trim().length in 1..80) { "মডেলের নাম লিখুন।" }
            require(lowStockThreshold in 0..10_000) { "সঠিক লো-স্টক সীমা লিখুন।" }

            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "brand" to brand.trim(),
                    "modelName" to modelName.trim(),
                    "variant" to variant.trim().take(50),
                    "lowStockThreshold" to lowStockThreshold,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Updates product prices ONLY in the catalog and records an immutable priceHistory entry.
     * Existing memos and past reports are completely unaffected because they store frozen snapshots.
     */
    suspend fun updateProductPrice(
        productId: String,
        newBuyPrice: Long,
        newSellPrice: Long,
        reason: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "পণ্যটি পাওয়া যায়নি।" }
            require(newBuyPrice in 0..10_000_000) { "সঠিক নতুন ক্রয়মূল্য লিখুন।" }
            require(newSellPrice in 0..10_000_000) { "সঠিক নতুন বিক্রয়মূল্য লিখুন।" }

            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("পণ্যটি আর তালিকায় নেই।")
                val oldBuy = snap.getLong("buyPrice") ?: 0L
                val oldSell = snap.getLong("sellPrice") ?: 0L
                tx.update(
                    docRef,
                    mapOf(
                        "buyPrice" to newBuyPrice,
                        "sellPrice" to newSellPrice,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val histRef = docRef.collection("priceHistory").document()
                val cleanReason = reason.trim().ifBlank { "বাজার দামের পরিবর্তন" }.take(120)
                tx.set(
                    histRef,
                    mapOf(
                        "productId" to productId,
                        "oldBuyPrice" to oldBuy,
                        "newBuyPrice" to newBuyPrice,
                        "oldSellPrice" to oldSell,
                        "newSellPrice" to newSellPrice,
                        "reason" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(
        productId: String,
        deltaQty: Long,
        note: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "পণ্যটি পাওয়া যায়নি।" }
            require(deltaQty != 0L && deltaQty in -100_000..100_000) { "সঠিক সংখ্যা লিখুন।" }

            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("পণ্যটি আর তালিকায় নেই।")
                val current = snap.getLong("stockQty") ?: 0L
                val updated = current + deltaQty
                if (updated < 0L) throw IllegalStateException("পর্যাপ্ত স্টক নেই (বর্তমান: $current টি)।")
                if (updated > 100_000L) throw IllegalStateException("স্টকের সর্বোচ্চ সীমা অতিক্রম করেছে।")
                tx.update(
                    docRef,
                    mapOf(
                        "stockQty" to updated,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val logRef = docRef.collection("stockLogs").document()
                val cleanNote = note.trim().ifBlank {
                    if (deltaQty > 0) "নতুন স্টক যোগ" else "স্টক কমানো হয়েছে"
                }.take(120)
                tx.set(
                    logRef,
                    mapOf(
                        "productId" to productId,
                        "deltaQty" to deltaQty,
                        "previousQty" to current,
                        "newQty" to updated,
                        "note" to cleanNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var path = "users/unauthenticated/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "পণ্যটি পাওয়া যায়নি।" }
            val ref = userDoc(uid).collection("products").document(productId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomer(
        name: String,
        shopName: String,
        phone: String,
        address: String,
        openingDue: Long = 0L,
    ): Result<String> {
        var path = "users/unauthenticated/customers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "ক্রেতার নাম লিখুন।" }
            require(openingDue in 0..1_000_000_000) { "সঠিক আগের বাকি লিখুন।" }
            val docRef = userDoc(uid).collection("customers").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "shopName" to shopName.trim().take(80),
                    "phone" to phone.trim().take(24),
                    "address" to address.trim().take(160),
                    "totalPurchase" to openingDue,
                    "totalDue" to openingDue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomer(
        customerId: String,
        name: String,
        shopName: String,
        phone: String,
        address: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/customers/$customerId"
        return try {
            val uid = requireUserId()
            require(customerId.isNotBlank()) { "ক্রেতা পাওয়া যায়নি।" }
            require(name.trim().length in 1..80) { "ক্রেতার নাম লিখুন।" }
            val ref = userDoc(uid).collection("customers").document(customerId)
            path = ref.path
            ref.update(
                mapOf(
                    "name" to name.trim(),
                    "shopName" to shopName.trim().take(80),
                    "phone" to phone.trim().take(24),
                    "address" to address.trim().take(160),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        var path = "users/unauthenticated/customers/$customerId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("customers").document(customerId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Creates an immutable sales memo with completely frozen line-item price snapshots.
     * Atomically decrements stock quantities and updates the customer's totalPurchase & totalDue.
     */
    suspend fun createMemo(request: CreateMemoRequest): Result<Memo> {
        var path = "users/unauthenticated/memos"
        return try {
            val uid = requireUserId()
            require(request.items.isNotEmpty() && request.items.size <= 30) {
                "একটি মেমোতে ১ থেকে ৩০ টি পণ্য যোগ করা যাবে।"
            }
            val cleanCustName = request.customerName.trim().ifBlank { "নগদ ক্রেতা" }.take(80)
            val frozenItems = request.items.map { input ->
                val lineTotal = input.unitSellPrice * input.quantity
                val lineProfit = (input.unitSellPrice - input.unitBuyPrice) * input.quantity
                MemoLineItem(
                    productId = input.productId,
                    brand = input.brand.take(40),
                    modelName = input.modelName.take(80),
                    variant = input.variant.take(50),
                    unitBuyPrice = input.unitBuyPrice,
                    unitSellPrice = input.unitSellPrice,
                    quantity = input.quantity,
                    lineTotal = lineTotal,
                    lineProfit = lineProfit,
                )
            }
            val subtotal = frozenItems.sumOf { it.lineTotal }
            val cleanPercent = (kotlin.math.round(request.commissionPercent * 100.0) / 100.0).coerceIn(0.0, 100.0)
            val discount = request.discount.coerceIn(0L, subtotal)
            val grandTotal = subtotal - discount
            val paidAmount = request.paidAmount.coerceIn(0L, grandTotal)
            val dueAmount = grandTotal - paidAmount
            val totalUnits = frozenItems.sumOf { it.quantity }
            val totalProfit = frozenItems.sumOf { it.lineProfit } - discount

            if (dueAmount > 0L && request.existingCustomerId.isNullOrBlank() && request.customerName.trim().isBlank()) {
                throw IllegalArgumentException("বাকি রাখার জন্য ক্রেতার নাম লিখুন।")
            }

            val dateKey = FormatUtils.todayDateKey()
            val monthKey = FormatUtils.currentMonthKey()
            val memoRef = userDoc(uid).collection("memos").document()
            path = memoRef.path

            val shouldCreateCustomer = request.existingCustomerId.isNullOrBlank() &&
                (dueAmount > 0L || request.customerName.trim().isNotBlank() && request.customerPhone.trim().isNotBlank())
            val resolvedCustomerRef = when {
                !request.existingCustomerId.isNullOrBlank() ->
                    userDoc(uid).collection("customers").document(request.existingCustomerId)
                shouldCreateCustomer ->
                    userDoc(uid).collection("customers").document()
                else -> null
            }
            val resolvedCustomerId = resolvedCustomerRef?.id ?: "walk_in"

            // Group requested quantities by productId so duplicates combine cleanly
            val qtyByProduct = frozenItems.groupBy { it.productId }
                .mapValues { entry -> entry.value.sumOf { it.quantity } }

            db.runTransaction { tx ->
                // 1. ALL READS FIRST
                val productSnaps = qtyByProduct.keys.associateWith { productId ->
                    tx.get(userDoc(uid).collection("products").document(productId))
                }
                val existingCustSnap = if (!request.existingCustomerId.isNullOrBlank() && resolvedCustomerRef != null) {
                    tx.get(resolvedCustomerRef)
                } else {
                    null
                }

                // 2. VALIDATE STOCK
                val newStocks = mutableMapOf<String, Pair<Long, Long>>() // id -> (oldQty, newQty)
                for ((productId, reqQty) in qtyByProduct) {
                    val snap = productSnaps[productId]
                    if (snap == null || !snap.exists()) {
                        throw IllegalStateException("একটি পণ্য স্টক তালিকা থেকে মুছে ফেলা হয়েছে।")
                    }
                    val currentStock = snap.getLong("stockQty") ?: 0L
                    val updatedStock = currentStock - reqQty
                    if (updatedStock < 0L) {
                        val model = snap.getString("modelName") ?: ""
                        throw IllegalStateException("$model-এর পর্যাপ্ত স্টক নেই (বর্তমান: $currentStock টি)।")
                    }
                    newStocks[productId] = currentStock to updatedStock
                }

                // 3. ALL WRITES
                for ((productId, pair) in newStocks) {
                    val prodRef = userDoc(uid).collection("products").document(productId)
                    tx.update(
                        prodRef,
                        mapOf(
                            "stockQty" to pair.second,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    val logRef = prodRef.collection("stockLogs").document()
                    tx.set(
                        logRef,
                        mapOf(
                            "productId" to productId,
                            "deltaQty" to -(pair.first - pair.second),
                            "previousQty" to pair.first,
                            "newQty" to pair.second,
                            "note" to "মেমো ${request.memoNumber}",
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                if (resolvedCustomerRef != null) {
                    if (existingCustSnap != null && existingCustSnap.exists()) {
                        val prevPurchase = existingCustSnap.getLong("totalPurchase") ?: 0L
                        val prevDue = existingCustSnap.getLong("totalDue") ?: 0L
                        tx.update(
                            resolvedCustomerRef,
                            mapOf(
                                "totalPurchase" to (prevPurchase + grandTotal),
                                "totalDue" to (prevDue + dueAmount),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    } else if (shouldCreateCustomer) {
                        tx.set(
                            resolvedCustomerRef,
                            mapOf(
                                "name" to cleanCustName,
                                "shopName" to request.customerShopName.trim().take(80),
                                "phone" to request.customerPhone.trim().take(24),
                                "address" to request.customerAddress.trim().take(160),
                                "totalPurchase" to grandTotal,
                                "totalDue" to dueAmount,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }

                tx.set(
                    memoRef,
                    mapOf(
                        "memoNumber" to request.memoNumber.take(40),
                        "customerId" to resolvedCustomerId,
                        "customerName" to cleanCustName,
                        "customerShopName" to request.customerShopName.trim().take(80),
                        "customerPhone" to request.customerPhone.trim().take(24),
                        "dateKey" to dateKey,
                        "monthKey" to monthKey,
                        "items" to frozenItems.map { it.toMap() },
                        "totalUnits" to totalUnits,
                        "subtotal" to subtotal,
                        "discount" to discount,
                        "commissionPercent" to cleanPercent,
                        "grandTotal" to grandTotal,
                        "paidAmount" to paidAmount,
                        "dueAmount" to dueAmount,
                        "totalProfit" to totalProfit,
                        "note" to request.note.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()

            val created = Memo(
                id = memoRef.id,
                memoNumber = request.memoNumber,
                customerId = resolvedCustomerId,
                customerName = cleanCustName,
                customerShopName = request.customerShopName.trim(),
                customerPhone = request.customerPhone.trim(),
                dateKey = dateKey,
                monthKey = monthKey,
                items = frozenItems,
                totalUnits = totalUnits,
                subtotal = subtotal,
                discount = discount,
                commissionPercent = cleanPercent,
                grandTotal = grandTotal,
                paidAmount = paidAmount,
                dueAmount = dueAmount,
                totalProfit = totalProfit,
                note = request.note.trim(),
                createdAt = Timestamp.now(),
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun collectDuePayment(
        customerId: String,
        amount: Long,
        method: PaymentMethod,
        note: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/customers/$customerId"
        return try {
            val uid = requireUserId()
            require(customerId.isNotBlank()) { "ক্রেতা পাওয়া যায়নি।" }
            require(amount > 0L) { "জমার পরিমাণ ০-এর বেশি হতে হবে।" }

            val custRef = userDoc(uid).collection("customers").document(customerId)
            val payRef = userDoc(uid).collection("payments").document()
            path = custRef.path
            val dateKey = FormatUtils.todayDateKey()
            val monthKey = FormatUtils.currentMonthKey()

            db.runTransaction { tx ->
                val snap = tx.get(custRef)
                if (!snap.exists()) throw IllegalStateException("ক্রেতার হিসাব পাওয়া যায়নি।")
                val currentDue = snap.getLong("totalDue") ?: 0L
                val custName = snap.getString("name") ?: "ক্রেতা"
                if (amount > currentDue) {
                    throw IllegalStateException("জমার পরিমাণ বর্তমান বাকির (${FormatUtils.formatTaka(currentDue)}) চেয়ে বেশি হতে পারবে না।")
                }
                tx.update(
                    custRef,
                    mapOf(
                        "totalDue" to (currentDue - amount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    payRef,
                    mapOf(
                        "customerId" to customerId,
                        "customerName" to custName.take(80),
                        "amount" to amount,
                        "method" to method.name,
                        "note" to note.trim().take(120),
                        "dateKey" to dateKey,
                        "monthKey" to monthKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all dealership business data for the signed-in owner:
     * products (plus priceHistory & stockLogs), memos, due payments, and customers.
     * Customers with pending due have totalDue reset to 0 before deletion to respect
     * the single-customer deletion guard in firestore.rules.
     */
    suspend fun deleteAllBusinessData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val root = userDoc(uid)
            path = root.path

            val toDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()

            val productsSnap = root.collection("products").get().await()
            for (productDoc in productsSnap.documents) {
                val histSnap = productDoc.reference.collection("priceHistory").get().await()
                histSnap.documents.forEach { toDelete.add(it.reference) }
                val logsSnap = productDoc.reference.collection("stockLogs").get().await()
                logsSnap.documents.forEach { toDelete.add(it.reference) }
                toDelete.add(productDoc.reference)
            }

            val memosSnap = root.collection("memos").get().await()
            memosSnap.documents.forEach { toDelete.add(it.reference) }

            val paymentsSnap = root.collection("payments").get().await()
            paymentsSnap.documents.forEach { toDelete.add(it.reference) }

            val customersSnap = root.collection("customers").get().await()
            val customersWithDue = customersSnap.documents.filter { (it.getLong("totalDue") ?: 0L) > 0L }
            customersWithDue.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "totalDue" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            customersSnap.documents.forEach { toDelete.add(it.reference) }

            toDelete.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        const val BATCH_CHUNK_SIZE = 400
    }
}
