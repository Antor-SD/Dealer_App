package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CreateMemoRequest
import com.example.data.Customer
import com.example.data.DealerProfile
import com.example.data.DealerRepository
import com.example.data.DuePayment
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.NewMemoItemInput
import com.example.data.PaymentMethod
import com.example.data.PriceHistoryEntry
import com.example.data.Product
import com.example.data.StockLogEntry
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppEvent {
    data class Message(val text: String) : AppEvent
    data class MemoCreated(val memo: Memo) : AppEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class DealerViewModel(
    private val repository: DealerRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedProductIdForAudit = MutableStateFlow<String?>(null)

    private fun <T> Flow<T>.toSafeUiState(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.message ?: "তথ্য লোড করতে সমস্যা হয়েছে।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val profileState: StateFlow<UiState<DealerProfile>> =
        repository.observeProfile(currentUserId).toSafeUiState("profile")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).toSafeUiState("products")

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers(currentUserId).toSafeUiState("customers")

    val memosState: StateFlow<UiState<List<Memo>>> =
        repository.observeMemos(currentUserId).toSafeUiState("memos")

    val paymentsState: StateFlow<UiState<List<DuePayment>>> =
        repository.observePayments(currentUserId).toSafeUiState("payments")

    val priceHistoryState: StateFlow<UiState<List<PriceHistoryEntry>>> =
        _selectedProductIdForAudit.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observePriceHistory(currentUserId, pid)
        }.toSafeUiState("priceHistory")

    val stockLogsState: StateFlow<UiState<List<StockLogEntry>>> =
        _selectedProductIdForAudit.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeStockLogs(currentUserId, pid)
        }.toSafeUiState("stockLogs")

    fun selectProductForAudit(productId: String?) {
        _selectedProductIdForAudit.value = productId
    }

    fun saveProfile(shopName: String, ownerName: String, phone: String, address: String, onDone: () -> Unit = {}) {
        runMutation(successMessage = "দোকানের তথ্য সংরক্ষিত হয়েছে", onSuccess = { onDone() }) {
            repository.saveProfile(shopName, ownerName, phone, address)
        }
    }

    fun addProduct(
        brand: String,
        modelName: String,
        variant: String,
        buyPrice: Long,
        sellPrice: Long,
        stockQty: Long,
        lowStockThreshold: Long,
        onDone: () -> Unit = {},
    ) {
        runMutation(successMessage = "নতুন মোবাইল স্টকে যোগ হয়েছে", onSuccess = { onDone() }) {
            repository.addProduct(brand, modelName, variant, buyPrice, sellPrice, stockQty, lowStockThreshold)
        }
    }

    fun updateProductInfo(
        productId: String,
        brand: String,
        modelName: String,
        variant: String,
        lowStockThreshold: Long,
        onDone: () -> Unit = {},
    ) {
        runMutation(successMessage = "পণ্যের তথ্য আপডেট হয়েছে", onSuccess = { onDone() }) {
            repository.updateProductInfo(productId, brand, modelName, variant, lowStockThreshold)
        }
    }

    fun updateProductPrice(
        productId: String,
        newBuyPrice: Long,
        newSellPrice: Long,
        reason: String,
        onDone: () -> Unit = {},
    ) {
        runMutation(
            successMessage = "দাম আপডেট হয়েছে (পুরোনো মেমো অপরিবর্তিত থাকবে)",
            onSuccess = { onDone() },
        ) {
            repository.updateProductPrice(productId, newBuyPrice, newSellPrice, reason)
        }
    }

    fun adjustStock(productId: String, deltaQty: Long, note: String, onDone: () -> Unit = {}) {
        val msg = if (deltaQty > 0) "স্টক সফলভাবে যোগ হয়েছে" else "স্টক আপডেট হয়েছে"
        runMutation(successMessage = msg, onSuccess = { onDone() }) {
            repository.adjustStock(productId, deltaQty, note)
        }
    }

    fun deleteProduct(productId: String, onDone: () -> Unit = {}) {
        runMutation(successMessage = "পণ্যটি তালিকা থেকে মুছে ফেলা হয়েছে", onSuccess = { onDone() }) {
            repository.deleteProduct(productId)
        }
    }

    fun addCustomer(
        name: String,
        shopName: String,
        phone: String,
        address: String,
        openingDue: Long = 0L,
        onDone: () -> Unit = {},
    ) {
        runMutation(successMessage = "ক্রেতার হিসাব যোগ হয়েছে", onSuccess = { onDone() }) {
            repository.addCustomer(name, shopName, phone, address, openingDue).map { Unit }
        }
    }

    fun updateCustomer(
        customerId: String,
        name: String,
        shopName: String,
        phone: String,
        address: String,
        onDone: () -> Unit = {},
    ) {
        runMutation(successMessage = "ক্রেতার তথ্য আপডেট হয়েছে", onSuccess = { onDone() }) {
            repository.updateCustomer(customerId, name, shopName, phone, address)
        }
    }

    fun deleteCustomer(customerId: String, onDone: () -> Unit = {}) {
        runMutation(successMessage = "ক্রেতা মুছে ফেলা হয়েছে", onSuccess = { onDone() }) {
            repository.deleteCustomer(customerId)
        }
    }

    fun collectDuePayment(
        customerId: String,
        amount: Long,
        method: PaymentMethod,
        note: String,
        onDone: () -> Unit = {},
    ) {
        runMutation(successMessage = "বাকি জমা সফলভাবে এন্ট্রি হয়েছে", onSuccess = { onDone() }) {
            repository.collectDuePayment(customerId, amount, method, note)
        }
    }

    fun createMemo(
        existingCustomerId: String?,
        customerName: String,
        customerShopName: String,
        customerPhone: String,
        customerAddress: String,
        items: List<NewMemoItemInput>,
        discount: Long,
        commissionPercent: Double = 0.0,
        paidAmount: Long,
        note: String,
        onDone: () -> Unit = {},
    ) {
        val currentMemos = (memosState.value as? UiState.Success)?.data.orEmpty()
        val today = FormatUtils.todayDateKey()
        val todayCount = currentMemos.count { it.dateKey == today }
        val memoNumber = FormatUtils.generateMemoNumber(todayCount)

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createMemo(
                CreateMemoRequest(
                    existingCustomerId = existingCustomerId,
                    customerName = customerName,
                    customerShopName = customerShopName,
                    customerPhone = customerPhone,
                    customerAddress = customerAddress,
                    items = items,
                    discount = discount,
                    commissionPercent = commissionPercent,
                    paidAmount = paidAmount,
                    note = note,
                    memoNumber = memoNumber,
                )
            )
            _isBusy.value = false
            result.onSuccess { memo ->
                _events.emit(AppEvent.MemoCreated(memo))
                _events.emit(AppEvent.Message("মেমো ${memo.memoNumber} তৈরি হয়েছে"))
                onDone()
            }.onFailure { err ->
                _events.emit(AppEvent.Message(err.localizedMessage ?: "মেমো তৈরি করতে সমস্যা হয়েছে।"))
            }
        }
    }

    fun deleteAllData(onDone: () -> Unit = {}) {
        runMutation(
            successMessage = "অ্যাপের সকল ডেটা সফলভাবে মুছে ফেলা হয়েছে",
            onSuccess = {
                _selectedProductIdForAudit.value = null
                onDone()
            },
        ) {
            repository.deleteAllBusinessData()
        }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(AppEvent.Message(text)) }
    }

    private fun runMutation(
        successMessage: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                _events.emit(AppEvent.Message(successMessage))
                onSuccess()
            }.onFailure { err ->
                _events.emit(AppEvent.Message(err.localizedMessage ?: "কাজটি সম্পন্ন হয়নি। আবার চেষ্টা করুন।"))
            }
        }
    }

    private companion object {
        const val TAG = "DealerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
