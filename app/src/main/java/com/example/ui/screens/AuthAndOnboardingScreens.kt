package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.model.Profession
import com.example.ui.components.ProviaLogoMark
import com.example.ui.components.ProviaPrimaryButton

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPhoneInfoDialog by remember { mutableStateOf(false) }

    // Silent auto sign-in check on launch
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProviaLogoMark(size = 42.dp)
                Column {
                    Text(
                        text = stringResource(R.string.brand_wordmark),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_auth_hero_1798460173605)
            } else null

            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AsyncImage(
                    model = R.drawable.img_auth_hero_1798460173605,
                    contentDescription = "Three isolated professional networks: Student, Business, and Farmer",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "One app. Three strictly\nprivate networks.",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Connect exclusively with peers in your profession — Student, Business, or Farmer. Enforced by backend database security rules.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Profession isolation summary pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NetworkPill(Icons.Rounded.School, "Student", Profession.STUDENT, Modifier.weight(1f))
                NetworkPill(Icons.Rounded.BusinessCenter, "Business", Profession.BUSINESS, Modifier.weight(1f))
                NetworkPill(Icons.Rounded.Agriculture, "Farmer", Profession.FARMER, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(28.dp))

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false },
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.continue_with_google),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { showPhoneInfoDialog = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("auth_setup_info_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Mobile OTP & Password setup info")
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Protected by Firebase Auth & Firestore isolation rules",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showPhoneInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPhoneInfoDialog = false },
            icon = { Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Authentication Configuration") },
            text = {
                Text(
                    "This MVP uses live Google Sign-In via Android Credential Manager. After signing in, you'll complete mobile number entry and select your immutable profession (Student, Business, or Farmer).\n\n" +
                        "To enable live SMS OTP, Email/Password login, and Forgot Password reset emails later, activate Phone Auth and Email/Password providers inside your Firebase Console."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPhoneInfoDialog = false }) {
                    Text("Got it")
                }
            },
        )
    }
}

@Composable
private fun NetworkPill(
    icon: ImageVector,
    label: String,
    profession: Profession,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = profession.containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, profession.accentColor.copy(alpha = 0.2f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = profession.accentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = profession.accentColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingFlowScreen(
    initialName: String,
    isBusy: Boolean,
    onComplete: (
        fullName: String,
        mobileNumber: String,
        profession: Profession,
        subcategory: String,
        bio: String,
        location: String,
        skills: List<String>,
        interests: List<String>,
        achievements: List<String>,
        phoneVerified: Boolean,
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) } // 0: Mobile+OTP, 1: Profession, 2: Subcategory, 3: Profile
    var fullName by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var mobileNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var phoneVerified by remember { mutableStateOf(false) }
    var demoOtp by remember { mutableStateOf("482910") }

    var selectedProfession by remember { mutableStateOf<Profession?>(null) }
    var selectedSubcategory by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var skillsText by remember { mutableStateOf("") }
    var interestsText by remember { mutableStateOf("") }
    var achievementsText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        // Top header with step progress
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (step > 0) {
                        IconButton(onClick = { step--; validationError = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        ProviaLogoMark(size = 32.dp)
                    }
                    Text(
                        text = "Step ${step + 1} of 4",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onSignOut) {
                        Text("Sign out")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (step + 1) / 4f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        AnimatedContent(
            targetState = step,
            label = "onboarding_step",
            modifier = Modifier.weight(1f),
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (currentStep) {
                    0 -> {
                        Text(
                            text = "Verify your identity",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Enter your full name and mobile number to secure your professional account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; validationError = null },
                            label = { Text("Full Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input"),
                        )

                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = {
                                mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                                phoneVerified = false
                                validationError = null
                            },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("+91 9876543210") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                if (phoneVerified) {
                                    Icon(Icons.Rounded.CheckCircle, "Verified", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_phone_input"),
                        )

                        if (!otpSent) {
                            OutlinedButton(
                                onClick = {
                                    if (mobileNumber.filter(Char::isDigit).length < 10) {
                                        validationError = "Please enter a valid mobile number (at least 10 digits)."
                                    } else {
                                        demoOtp = "482910"
                                        otpSent = true
                                        validationError = null
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_otp_button"),
                            ) {
                                Icon(Icons.Rounded.Sms, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send Verification OTP")
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Preview OTP mode: Enter code $demoOtp (Enable Firebase Phone Auth in Console for live SMS delivery).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter(Char::isDigit).take(6); validationError = null },
                                    label = { Text("6-digit OTP") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_otp_input"),
                                )
                                Button(
                                    onClick = {
                                        if (otpCode == demoOtp) {
                                            phoneVerified = true
                                            validationError = null
                                        } else {
                                            validationError = "Incorrect OTP. Enter $demoOtp to verify."
                                        }
                                    },
                                    enabled = !phoneVerified,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("verify_otp_button"),
                                ) {
                                    Text(if (phoneVerified) "Verified" else "Verify")
                                }
                            }
                        }

                        if (validationError != null) {
                            Text(
                                text = validationError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        ProviaPrimaryButton(
                            text = "Continue to Profession",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            testTag = "onboarding_next_step0",
                            onClick = {
                                when {
                                    fullName.trim().length < 2 -> validationError = "Please enter your full name."
                                    mobileNumber.filter(Char::isDigit).length < 10 -> validationError = "Please enter your mobile number."
                                    !phoneVerified -> validationError = "Please verify your mobile number using the OTP step."
                                    else -> {
                                        validationError = null
                                        step = 1
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    1 -> {
                        Text(
                            text = "Choose your profession",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Each profession is strictly isolated by database rules and cannot be changed later.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        Profession.entries.forEach { profession ->
                            val selected = selectedProfession == profession
                            val icon = when (profession) {
                                Profession.STUDENT -> Icons.Rounded.School
                                Profession.BUSINESS -> Icons.Rounded.BusinessCenter
                                Profession.FARMER -> Icons.Rounded.Agriculture
                            }
                            Surface(
                                color = if (selected) profession.containerColor else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) profession.accentColor else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        selectedProfession = profession
                                        selectedSubcategory = ""
                                        validationError = null
                                    }
                                    .testTag("select_profession_${profession.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(profession.containerColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(icon, null, tint = profession.accentColor, modifier = Modifier.size(28.dp))
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profession.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = profession.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = profession.accentColor,
                                        )
                                    }
                                }
                            }
                        }

                        if (validationError != null) {
                            Text(validationError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        ProviaPrimaryButton(
                            text = "Choose Subcategory",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            testTag = "onboarding_next_step1",
                            onClick = {
                                if (selectedProfession == null) {
                                    validationError = "Please select one profession to continue."
                                } else {
                                    step = 2
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    2 -> {
                        val profession = selectedProfession ?: Profession.STUDENT
                        Text(
                            text = "Select your focus area",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "This personalizes your ${profession.displayName} feed, suggested peers, and communities.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            profession.subcategories.forEach { sub ->
                                FilterChip(
                                    selected = selectedSubcategory == sub,
                                    onClick = {
                                        selectedSubcategory = sub
                                        validationError = null
                                    },
                                    label = { Text(sub) },
                                    modifier = Modifier.height(48.dp),
                                )
                            }
                        }

                        if (validationError != null) {
                            Text(validationError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        ProviaPrimaryButton(
                            text = "Build Profile",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            testTag = "onboarding_next_step2",
                            onClick = {
                                if (selectedSubcategory.isBlank()) {
                                    validationError = "Pick a subcategory to continue."
                                } else {
                                    step = 3
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    3 -> {
                        val profession = selectedProfession ?: Profession.STUDENT
                        Text(
                            text = "Create your profile",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Introduce yourself to fellow ${profession.displayName.lowercase()} members.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(400) },
                            label = { Text("Bio") },
                            placeholder = { Text("What are you learning, building, or growing?") },
                            minLines = 3,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it.take(80) },
                            label = { Text("City / District") },
                            placeholder = { Text("e.g., Jalaun, Lucknow, Delhi") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = skillsText,
                            onValueChange = { skillsText = it },
                            label = { Text("Skills (comma-separated)") },
                            placeholder = {
                                Text(
                                    when (profession) {
                                        Profession.STUDENT -> "Biology, Physics, Python"
                                        Profession.BUSINESS -> "Sales, Finance, Operations"
                                        Profession.FARMER -> "Organic, Drip Irrigation, Soil Testing"
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = interestsText,
                            onValueChange = { interestsText = it },
                            label = { Text("Interests (comma-separated)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = achievementsText,
                            onValueChange = { achievementsText = it },
                            label = { Text("Achievements (optional, comma-separated)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        ProviaPrimaryButton(
                            text = if (isBusy) "Creating Profile..." else "Enter ${profession.displayName} Network",
                            enabled = !isBusy,
                            testTag = "finish_onboarding_button",
                            onClick = {
                                onComplete(
                                    fullName.trim(),
                                    mobileNumber.trim(),
                                    profession,
                                    selectedSubcategory.trim(),
                                    bio.trim(),
                                    location.trim(),
                                    skillsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    interestsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    achievementsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    phoneVerified,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
