package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SpiderPaymentQrUtil
import com.example.model.PaymentOrder
import com.example.model.WalletConfig
import com.example.ui.components.SpiderArtworkImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

private enum class AddCoinsStep {
    ENTER_AMOUNT,
    CHECKOUT_QR
}

private enum class CheckoutBannerTone {
    PENDING,
    SUCCESS,
    ERROR
}

private data class CheckoutBannerMessage(
    val tone: CheckoutBannerTone,
    val message: String
)

private val PayBlue = Color(0xFF0095F6)
private val PaySlateBg = Color(0xFFF3F5F8)
private val PayInk = Color(0xFF0F172A)
private val PayInkSecondary = Color(0xFF64748B)
private val PayBorder = Color(0xFFE2E8F0)
private val PayGreenBg = Color(0xFFE8F8F0)
private val PayGreenText = Color(0xFF0F7B47)
private val PayAmberBg = Color(0xFFFEF3C7)
private val PayAmberText = Color(0xFFB45309)
private val PayPendingOrange = Color(0xFFEA580C)
private val PayBlueTint = Color(0xFFEFF6FF)
private val PayBlueText = Color(0xFF0369A1)

@Composable
fun AddCoinsCheckoutDialog(
    walletConfig: WalletConfig,
    onCreateOrder: (String, Double, String, (Boolean, PaymentOrder?, String?) -> Unit) -> Unit,
    onObserveOrder: (String) -> Flow<PaymentOrder?>,
    onVerifyOrder: (String, (Boolean, PaymentOrder?, String?) -> Unit) -> Unit,
    onAttachUtr: (String, String, (Boolean, String?, String?) -> Unit) -> Unit,
    onRefreshWallet: () -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember { mutableStateOf(AddCoinsStep.ENTER_AMOUNT) }
    var amountText by remember { mutableStateOf("50") }
    var createError by remember { mutableStateOf<String?>(null) }

    var activeOrderId by remember { mutableStateOf("") }
    var activeAmount by remember { mutableStateOf(50.0) }
    var sessionSeed by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            if (step == AddCoinsStep.CHECKOUT_QR) {
                step = AddCoinsStep.ENTER_AMOUNT
            } else {
                onDismiss()
            }
        }

        if (step == AddCoinsStep.ENTER_AMOUNT) {
            EnterAmountStep(
                amountText = amountText,
                errorText = createError,
                onAmountChange = { updated ->
                    amountText = updated
                    createError = null
                },
                onBack = onDismiss,
                onProceedToPay = { amount ->
                    createError = null
                    activeOrderId = SpiderPaymentQrUtil.generateOrderRef()
                    activeAmount = amount
                    sessionSeed++
                    step = AddCoinsStep.CHECKOUT_QR
                }
            )
        } else {
            CheckoutQrStep(
                orderRef = activeOrderId,
                amount = activeAmount,
                sessionSeed = sessionSeed,
                walletConfig = walletConfig,
                onCreateOrder = onCreateOrder,
                onObserveOrder = onObserveOrder,
                onVerifyOrder = onVerifyOrder,
                onAttachUtr = onAttachUtr,
                onRefreshWallet = onRefreshWallet,
                onRegenerateOrder = {
                    activeOrderId = SpiderPaymentQrUtil.generateOrderRef()
                    sessionSeed++
                },
                onBack = { step = AddCoinsStep.ENTER_AMOUNT },
                onCloseDone = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnterAmountStep(
    amountText: String,
    errorText: String?,
    onAmountChange: (String) -> Unit,
    onBack: () -> Unit,
    onProceedToPay: (Double) -> Unit
) {
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val isValidAmount = parsedAmount in 1.0..100000.0
    val quickAmounts = remember { listOf(10, 50, 100, 200, 500, 1000) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("add_coins_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PayInk
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Add Money",
                color = PayInk,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = PayBlueTint,
                border = BorderStroke(1.dp, PayBlue.copy(alpha = 0.25f))
            ) {
                Text(
                    text = "1 Coin = ₹1",
                    color = PayBlueText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter Amount",
                        color = PayInkSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, if (isValidAmount) PayInk else PayBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "₹",
                                color = PayInk,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = "0",
                                        color = PayInkSecondary.copy(alpha = 0.5f),
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                BasicTextField(
                                    value = amountText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(6)
                                        onAmountChange(digits)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    cursorBrush = SolidColor(PayBlue),
                                    textStyle = TextStyle(
                                        color = PayInk,
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_coins_amount_input")
                                )
                            }
                        }
                    }

                    if (isValidAmount) {
                        Text(
                            text = "You will receive ${parsedAmount.toInt()} Deposit Coins (50 Coins = ₹50)",
                            color = PayGreenText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Enter an amount between ₹1 and ₹1,00,000",
                            color = PayInkSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Add",
                        color = PayInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        quickAmounts.forEach { preset ->
                            val selected = amountText == preset.toString()
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) PayBlue else Color.White,
                                border = BorderStroke(1.dp, if (selected) PayBlue else PayBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        onAmountChange(preset.toString())
                                    }
                                    .testTag("quick_add_chip_$preset")
                            ) {
                                Text(
                                    text = "₹$preset",
                                    color = if (selected) Color.White else PayInk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                errorText?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEE2E2),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = Color(0xFFB91C1C),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = { onProceedToPay(parsedAmount) },
                    enabled = isValidAmount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PayBlue,
                        contentColor = Color.White,
                        disabledContainerColor = PayBlue.copy(alpha = 0.4f),
                        disabledContentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("proceed_to_pay_button")
                ) {
                    Text(
                        text = "PROCEED TO PAY",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckoutQrStep(
    orderRef: String,
    amount: Double,
    sessionSeed: Int,
    walletConfig: WalletConfig,
    onCreateOrder: (String, Double, String, (Boolean, PaymentOrder?, String?) -> Unit) -> Unit,
    onObserveOrder: (String) -> Flow<PaymentOrder?>,
    onVerifyOrder: (String, (Boolean, PaymentOrder?, String?) -> Unit) -> Unit,
    onAttachUtr: (String, String, (Boolean, String?, String?) -> Unit) -> Unit,
    onRefreshWallet: () -> Unit,
    onRegenerateOrder: () -> Unit,
    onBack: () -> Unit,
    onCloseDone: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var orderSubmitted by remember(orderRef, sessionSeed) { mutableStateOf(false) }
    var submittedOrder by remember(orderRef, sessionSeed) { mutableStateOf<PaymentOrder?>(null) }

    val orderFlow = remember(orderRef, orderSubmitted) {
        if (orderSubmitted) onObserveOrder(orderRef) else flowOf(null)
    }
    val observedOrder by orderFlow.collectAsStateWithLifecycle(initialValue = null)
    val liveOrder = observedOrder ?: submittedOrder

    var secondsRemaining by remember(orderRef, sessionSeed) { mutableIntStateOf(300) }
    var verifying by remember { mutableStateOf(false) }
    var banner by remember(orderRef, sessionSeed) { mutableStateOf<CheckoutBannerMessage?>(null) }

    var showUtrEditor by remember(orderRef, sessionSeed) { mutableStateOf(false) }
    var utrText by remember(orderRef, sessionSeed) { mutableStateOf("") }
    var savingUtr by remember { mutableStateOf(false) }

    val orderStatus = liveOrder?.status ?: "READY"
    val isApproved = orderStatus == "APPROVED" || orderStatus == "VERIFIED"
    val isRejected = orderStatus == "REJECTED" || orderStatus == "FAILED"

    val formattedAmount = remember(amount) { SpiderPaymentQrUtil.formatInrAmount(amount) }
    val upiUri = remember(walletConfig.upiId, amount, orderRef) {
        SpiderPaymentQrUtil.buildUpiPaymentUri(
            upiId = walletConfig.upiId,
            amount = amount,
            orderRef = orderRef,
            merchantName = "Spider Esports"
        )
    }

    var qrBitmap by remember(upiUri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(upiUri) {
        qrBitmap = if (upiUri != null) {
            withContext(Dispatchers.Default) {
                SpiderPaymentQrUtil.generateQrImageBitmap(upiUri, sizePx = 512)
            }
        } else {
            null
        }
    }

    // 5-minute countdown timer
    LaunchedEffect(orderRef, sessionSeed, isApproved, isRejected) {
        while (secondsRemaining > 0 && !isApproved && !isRejected) {
            delay(1000L)
            secondsRemaining--
        }
    }

    // Auto-react when live listener detects Admin approval or rejection
    LaunchedEffect(orderStatus) {
        when (orderStatus) {
            "APPROVED", "VERIFIED" -> {
                onRefreshWallet()
                banner = CheckoutBannerMessage(
                    tone = CheckoutBannerTone.SUCCESS,
                    message = "Payment verified! +${amount.toInt()} Coins credited to your Deposit balance."
                )
            }
            "REJECTED", "FAILED" -> {
                banner = CheckoutBannerMessage(
                    tone = CheckoutBannerTone.ERROR,
                    message = "Payment was rejected or could not be matched. Please contact support if paid."
                )
            }
        }
    }

    // Auto-hide transient pending banner after 4s
    LaunchedEffect(banner) {
        if (banner?.tone == CheckoutBannerTone.PENDING) {
            delay(4000L)
            if (banner?.tone == CheckoutBannerTone.PENDING) {
                banner = null
            }
        }
    }

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val rawResponse = result.data?.getStringExtra("response")
        val parsed = SpiderPaymentQrUtil.parseUpiActivityResponse(rawResponse)
        val isSuccess = result.resultCode == Activity.RESULT_OK &&
            parsed.status == "SUCCESS" &&
            parsed.bestReference.trim().length >= 6

        when {
            isSuccess -> {
                val ref = parsed.bestReference.trim()
                utrText = ref
                verifying = true
                onCreateOrder(orderRef, amount, ref) { ok, created, err ->
                    verifying = false
                    if (ok) {
                        orderSubmitted = true
                        submittedOrder = created
                        banner = CheckoutBannerMessage(
                            tone = CheckoutBannerTone.PENDING,
                            message = "Payment reference ($ref) submitted. Awaiting server verification."
                        )
                    } else {
                        banner = CheckoutBannerMessage(
                            tone = CheckoutBannerTone.ERROR,
                            message = err ?: "Unable to submit payment reference."
                        )
                    }
                }
            }
            parsed.status == "SUBMITTED" -> {
                showUtrEditor = true
                if (parsed.bestReference.isNotBlank()) {
                    utrText = parsed.bestReference.trim()
                }
                banner = CheckoutBannerMessage(
                    tone = CheckoutBannerTone.PENDING,
                    message = "UPI transfer is pending in your bank app. Enter your UTR above once completed."
                )
            }
            else -> {
                banner = CheckoutBannerMessage(
                    tone = CheckoutBannerTone.ERROR,
                    message = "Payment cancelled or did not complete. Nothing was submitted."
                )
            }
        }
    }

    fun launchUpiApp(appName: String) {
        if (secondsRemaining <= 0) {
            banner = CheckoutBannerMessage(
                tone = CheckoutBannerTone.ERROR,
                message = "QR session expired. Tap Refresh QR to generate a new checkout session."
            )
            return
        }
        val uri = upiUri
        if (uri == null) {
            banner = CheckoutBannerMessage(
                tone = CheckoutBannerTone.PENDING,
                message = "Merchant UPI ID is not configured yet. Scan the QR code above."
            )
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, uri.toUri())
        val chooser = Intent.createChooser(intent, "Pay ₹$formattedAmount via $appName")
        val launched = runCatching { upiLauncher.launch(chooser) }.isSuccess
        if (!launched) {
            banner = CheckoutBannerMessage(
                tone = CheckoutBannerTone.ERROR,
                message = "No UPI app installed on this device. Scan the QR using another phone."
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaySlateBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Minimal Checkout Back Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Change Amount",
                    tint = PayInk
                )
            }
            Text(
                text = "Checkout",
                color = PayInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCloseDone) {
                Text("Cancel", color = PayInkSecondary, fontSize = 13.sp)
            }
        }

        // Scrollable Checkout Card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, PayBorder),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Gateway & Secure Checkout Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = PayBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Spider Pay",
                                color = PayInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFF1F5F9)
                            ) {
                                Text(
                                    text = "GATEWAY",
                                    color = PayInkSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = PayGreenBg
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = PayGreenText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Secure Checkout",
                                    color = PayGreenText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Verified Merchant Pill
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PayGreenBg
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = PayGreenText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "VERIFIED MERCHANT",
                                color = PayGreenText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    // Merchant Name + Order Ref
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "SPIDER ESPORTS",
                            color = PayInk,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Order Ref: $orderRef",
                                color = PayInkSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.testTag("checkout_order_ref")
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(orderRef)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy Order Reference",
                                    tint = PayInkSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PayBorder)

                    // Total Amount To Pay
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TOTAL AMOUNT TO PAY",
                            color = PayInkSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "₹$formattedAmount",
                            color = PayBlue,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("checkout_total_amount")
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = PayGreenBg
                        ) {
                            Text(
                                text = "+${amount.toInt()} Deposit Coins (1 Coin = ₹1)",
                                color = PayGreenText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Countdown Pill
                    if (!isApproved && !isRejected) {
                        if (secondsRemaining > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PayAmberBg
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Timer,
                                        contentDescription = null,
                                        tint = PayAmberText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Expires in ${SpiderPaymentQrUtil.formatCountdown(secondsRemaining)}",
                                        color = PayAmberText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("checkout_countdown")
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier.clickable(onClick = onRegenerateOrder)
                            ) {
                                Text(
                                    text = "QR Session Expired • Tap to Refresh QR",
                                    color = Color(0xFFB91C1C),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Dynamic Exact-Amount QR Code Frame
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, PayBorder),
                        modifier = Modifier
                            .size(216.dp)
                            .testTag("checkout_qr_box")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        ) {
                            when {
                                qrBitmap != null -> {
                                    Image(
                                        bitmap = qrBitmap!!,
                                        contentDescription = "Exact-amount UPI QR for ₹$formattedAmount",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                walletConfig.qrImageUrl.isNotBlank() -> {
                                    SpiderArtworkImage(
                                        imageUrl = walletConfig.qrImageUrl,
                                        presetKey = "logo",
                                        contentDescription = "Merchant UPI QR Code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.QrCode2,
                                            contentDescription = null,
                                            tint = PayAmberText,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Text(
                                            text = "Merchant UPI ID / QR is not set by Admin yet.",
                                            color = PayAmberText,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = if (upiUri != null) {
                            "Scan this QR with any supported UPI app to pay exact ₹$formattedAmount"
                        } else {
                            "Scan this QR with any supported UPI app to complete your payment"
                        },
                        color = PayInkSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )

                    // Supported UPI App Chips (also launch exact-amount UPI intent)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Google Pay", "PhonePe", "Paytm", "BHIM", "Cred UPI").forEach { appLabel ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, PayBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { launchUpiApp(appLabel) }
                            ) {
                                Text(
                                    text = appLabel,
                                    color = PayInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Live Payment Detection Pill
                    when {
                        isApproved -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PayGreenBg,
                                border = BorderStroke(1.dp, PayGreenText.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = PayGreenText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Payment verified! +${amount.toInt()} Coins credited",
                                        color = PayGreenText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        isRejected -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEE2E2),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFB91C1C),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Payment rejected or unmatched",
                                        color = Color(0xFFB91C1C),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        orderSubmitted -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PayBlueTint,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = PayBlue,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Waiting for payment confirmation...",
                                        color = PayBlueText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PayBlueTint,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCode2,
                                        contentDescription = null,
                                        tint = PayBlueText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "QR Ready — Scan & Pay with any UPI App",
                                        color = PayBlueText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // UTR Submission / Attachment (nothing hits Admin queue until payment/UTR is submitted)
                    if (!isApproved && !isRejected) {
                        TextButton(
                            onClick = { showUtrEditor = !showUtrEditor },
                            modifier = Modifier.testTag("toggle_utr_input")
                        ) {
                            Text(
                                text = when {
                                    showUtrEditor -> "Hide UTR Field"
                                    orderSubmitted -> "Update 12-digit UTR / Ref ID"
                                    else -> "Already paid? Attach Bank UTR / Ref ID"
                                },
                                color = PayBlueText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (showUtrEditor) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PayBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = utrText,
                                    onValueChange = { utrText = it },
                                    label = { Text("Enter Bank UTR / UPI Ref ID (min 6 chars)", color = PayInkSecondary) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PayBlue,
                                        unfocusedBorderColor = PayBorder,
                                        focusedTextColor = PayInk,
                                        unfocusedTextColor = PayInk
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_utr_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val cleanUtr = utrText.trim()
                                        savingUtr = true
                                        if (!orderSubmitted) {
                                            onCreateOrder(orderRef, amount, cleanUtr) { ok, created, err ->
                                                savingUtr = false
                                                if (ok) {
                                                    orderSubmitted = true
                                                    submittedOrder = created
                                                    showUtrEditor = false
                                                    banner = CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.PENDING,
                                                        message = "Payment reference ($cleanUtr) submitted for verification."
                                                    )
                                                } else {
                                                    banner = CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.ERROR,
                                                        message = err ?: "Unable to submit payment UTR."
                                                    )
                                                }
                                            }
                                        } else {
                                            onAttachUtr(orderRef, cleanUtr) { ok, _, err ->
                                                savingUtr = false
                                                banner = if (ok) {
                                                    showUtrEditor = false
                                                    CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.PENDING,
                                                        message = "UTR updated on $orderRef. Tap Verify Payment to check status."
                                                    )
                                                } else {
                                                    CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.ERROR,
                                                        message = err ?: "Unable to update UTR."
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    enabled = !savingUtr && utrText.trim().length >= 6,
                                    border = BorderStroke(1.dp, PayBlue),
                                    modifier = Modifier.fillMaxWidth().testTag("save_utr_button")
                                ) {
                                    Text(
                                        text = when {
                                            savingUtr -> "Submitting UTR..."
                                            orderSubmitted -> "Update UTR on Order"
                                            else -> "Submit Payment UTR"
                                        },
                                        color = PayBlue,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Secured by Spider Pay UPI Checkout • Exact Amount Locked",
                        color = PayInkSecondary.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Sticky Bottom Bar with Verify Button & Status Banner
        Surface(
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isApproved) {
                    Button(
                        onClick = onCloseDone,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PayGreenText,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("payment_done_button")
                    ) {
                        Text(
                            text = "DONE — +${amount.toInt()} COINS CREDITED",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            val cleanUtr = utrText.trim()
                            when {
                                orderSubmitted -> {
                                    verifying = true
                                    banner = null
                                    onVerifyOrder(orderRef) { ok, serverOrder, err ->
                                        verifying = false
                                        if (!ok) {
                                            banner = CheckoutBannerMessage(
                                                tone = CheckoutBannerTone.ERROR,
                                                message = err ?: "Could not check payment status on server."
                                            )
                                        } else {
                                            when (serverOrder?.status) {
                                                "APPROVED", "VERIFIED" -> {
                                                    banner = CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.SUCCESS,
                                                        message = "Payment verified! +${serverOrder.coinAmount.toInt()} Coins credited."
                                                    )
                                                }
                                                "REJECTED", "FAILED" -> {
                                                    banner = CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.ERROR,
                                                        message = "Payment rejected or unmatched. Contact support if debited."
                                                    )
                                                }
                                                else -> {
                                                    banner = CheckoutBannerMessage(
                                                        tone = CheckoutBannerTone.PENDING,
                                                        message = "Transaction is pending verification. Please wait."
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                cleanUtr.length >= 6 -> {
                                    verifying = true
                                    banner = null
                                    onCreateOrder(orderRef, amount, cleanUtr) { ok, created, err ->
                                        verifying = false
                                        if (ok) {
                                            orderSubmitted = true
                                            submittedOrder = created
                                            showUtrEditor = false
                                            banner = CheckoutBannerMessage(
                                                tone = CheckoutBannerTone.PENDING,
                                                message = "Payment reference ($cleanUtr) submitted. Awaiting verification."
                                            )
                                        } else {
                                            banner = CheckoutBannerMessage(
                                                tone = CheckoutBannerTone.ERROR,
                                                message = err ?: "Unable to submit payment reference."
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    showUtrEditor = true
                                    banner = CheckoutBannerMessage(
                                        tone = CheckoutBannerTone.PENDING,
                                        message = "No payment detected yet. If you completed the UPI transfer, enter your Bank UTR / Ref ID above and tap Verify Payment."
                                    )
                                }
                            }
                        },
                        enabled = !verifying,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PayBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("verify_payment_button")
                    ) {
                        if (verifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "VERIFY PAYMENT",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                }

                banner?.let { msg ->
                    val bgColor = when (msg.tone) {
                        CheckoutBannerTone.PENDING -> PayPendingOrange
                        CheckoutBannerTone.SUCCESS -> PayGreenText
                        CheckoutBannerTone.ERROR -> Color(0xFFDC2626)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bgColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_status_banner")
                    ) {
                        Text(
                            text = msg.message,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
