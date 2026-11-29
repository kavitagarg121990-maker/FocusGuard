package com.focusguard.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focusguard.app.service.FocusTimerManager
import com.focusguard.app.service.PermissionHelper
import com.focusguard.app.ui.components.ExamStudyAnimationCanvas
import com.focusguard.app.ui.components.GuardyMascotHead
import com.focusguard.app.ui.components.ParticleStoryCanvas
import com.focusguard.app.ui.components.ParticleStoryScene
import com.focusguard.app.ui.focus.FocusTimerMode
import com.focusguard.app.ui.theme.AmoledBlack
import com.focusguard.app.ui.theme.CardBorderDark
import com.focusguard.app.ui.theme.CardDark
import com.focusguard.app.ui.theme.GuardGold
import com.focusguard.app.ui.theme.GuardGreen
import com.focusguard.app.ui.theme.GuardRed
import com.focusguard.app.ui.theme.TextMuted
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinished: (launchQuickFocus: Boolean) -> Unit,
    viewModel: OnboardingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isSpeaking by viewModel.isVoiceSpeaking.collectAsState()
    val speechPulse by viewModel.speechPulse.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showWhyPermsSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.step > 0 || uiState.subStep > 0) {
        viewModel.previousStep()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val backgroundBrush = when (uiState.step) {
        8, 10 -> Brush.verticalGradient(
            listOf(Color(0xFF060606), Color(0xFF1B0707), Color(0xFF2B0B0B))
        )
        11, 12 -> Brush.verticalGradient(
            listOf(Color(0xFF061604), Color(0xFF0F2E0A), Color(0xFF0A2006))
        )
        else -> Brush.verticalGradient(listOf(AmoledBlack, AmoledBlack))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Progress indicator + Voice Mute/Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (uiState.step in 1..15) {
                    val progress = (uiState.step / 15f).coerceIn(0.06f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF242824))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (uiState.step in listOf(8, 10)) GuardRed else Color.White
                                )
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                IconButton(
                    onClick = { viewModel.toggleVoice() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle Guardy Voice",
                        tint = if (uiState.voiceEnabled) GuardGreen else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (uiState.step < 15) {
                    TextButton(onClick = { viewModel.skipToPermissions() }) {
                        Text("Skip", color = TextMuted, fontSize = 13.sp)
                    }
                }
            }

            AnimatedContent(
                targetState = uiState.step to uiState.subStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "OnboardingStepAnim"
            ) { (step, subStep) ->
                when (step) {
                    0 -> StepGuardyIntro(
                        isSpeaking = isSpeaking,
                        speechPulse = speechPulse,
                        onSpeak = { viewModel.speakLine(it, "intro") },
                        onContinue = { viewModel.nextStep() }
                    )
                    1 -> StepChatSelection(
                        question = "How did you hear about FocusGuard?",
                        options = viewModel.heardFromOptions,
                        selected = uiState.heardFrom,
                        onSpeak = { viewModel.speakLine(it, "q1") },
                        onSelect = { viewModel.setHeardFrom(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    2 -> StepChatSelection(
                        question = "Are you preparing for any exam?",
                        options = listOf("Yes", "No"),
                        selected = when (uiState.isPreparingExam) {
                            true -> "Yes"
                            false -> "No"
                            null -> ""
                        },
                        onSpeak = { viewModel.speakLine(it, "q2") },
                        onSelect = { viewModel.setPreparingExam(it == "Yes") },
                        onContinue = { viewModel.nextStep() }
                    )
                    3 -> StepExamPicker(
                        query = uiState.examSearchQuery,
                        exams = viewModel.availableExams,
                        selectedExam = uiState.selectedExam,
                        onSpeak = { viewModel.speakLine(it, "q3") },
                        onQueryChange = { viewModel.setExamSearchQuery(it) },
                        onSelectExam = { viewModel.setSelectedExam(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    4 -> StepChatSelection(
                        question = "How often do you study?",
                        options = viewModel.studyFrequencies,
                        selected = uiState.studyFrequency,
                        onSpeak = { viewModel.speakLine(it, "q4") },
                        onSelect = { viewModel.setStudyFrequency(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    5 -> StepChatSelection(
                        question = "Which is your biggest distraction?",
                        options = viewModel.distractionOptions,
                        selected = uiState.biggestDistraction,
                        onSpeak = { viewModel.speakLine(it, "q5") },
                        onSelect = { viewModel.setBiggestDistraction(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    6 -> StepMultiProblems(
                        options = viewModel.problemOptions,
                        selected = uiState.selectedProblems,
                        onSpeak = { viewModel.speakLine(it, "q6") },
                        onToggle = { viewModel.toggleProblem(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    7 -> StepScreenTime(
                        options = viewModel.screenTimeOptions,
                        selectedLabel = uiState.screenTimeLabel,
                        onSpeak = { viewModel.speakLine(it, "q7") },
                        onSelect = { label, hrs -> viewModel.setScreenTime(label, hrs) },
                        onContinue = { viewModel.nextStep() }
                    )
                    8 -> StepCrimsonFunnel(
                        subStep = subStep,
                        uiState = uiState,
                        onSpeak = { viewModel.speakLine(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    9 -> StepChatSelection(
                        question = "Do you even remember what you watch on your phone?",
                        options = listOf("No, I don't", "Yes, but only a few things"),
                        selected = uiState.remembersWatched,
                        onSpeak = { viewModel.speakLine(it, "q8") },
                        onSelect = { viewModel.setRemembersWatched(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    10 -> StepCrimsonImpact(
                        subStep = subStep,
                        uiState = uiState,
                        onSpeak = { viewModel.speakLine(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    11 -> StepEmeraldTestimonials(
                        onSpeak = { viewModel.speakLine(it, "reviews") },
                        onContinue = { viewModel.nextStep() }
                    )
                    12 -> StepEmeraldMission(
                        subStep = subStep,
                        uiState = uiState,
                        onSpeak = { viewModel.speakLine(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    13 -> StepStudyGoalAndSpecial(
                        uiState = uiState,
                        isSpeaking = isSpeaking,
                        speechPulse = speechPulse,
                        onSpeak = { viewModel.speakLine(it) },
                        onSelectGoal = { viewModel.setDailyGoalHours(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    14 -> StepFirstSchedule(
                        selectedSlot = uiState.selectedScheduleSlot,
                        onSpeak = { viewModel.speakLine(it, "sched") },
                        onSelectSlot = { viewModel.setScheduleSlot(it) },
                        onContinue = { viewModel.nextStep() }
                    )
                    15 -> StepPermissionsWizard(
                        uiState = uiState,
                        isSpeaking = isSpeaking,
                        speechPulse = speechPulse,
                        onSpeak = { viewModel.speakLine(it) },
                        onWhyClick = { showWhyPermsSheet = true },
                        onContinue = { viewModel.nextStep() }
                    )
                    16 -> StepKickoffWithExamPreview(
                        uiState = uiState,
                        authRequired = viewModel.remoteConfig.collectAsState().value.authRequiredOnOnboarding,
                        onTabChange = { viewModel.setAuthTab(it) },
                        onFieldChange = { n, e, p, pw, id ->
                            viewModel.updateAuthFields(n, e, p, pw, id)
                        },
                        onSpeak = { viewModel.speakLine(it) },
                        onSubmitAuth = { startQuick ->
                            viewModel.submitAuthAndComplete(startQuick) { quick ->
                                if (quick) {
                                    FocusTimerManager.start(
                                        context = context,
                                        mode = FocusTimerMode.TIMER,
                                        durationSeconds = 2 * 60,
                                        tag = uiState.examProfile.shortTitle,
                                        ultraFocus = false
                                    )
                                }
                                onFinished(quick)
                            }
                        },
                        onGoGuest = {
                            viewModel.completeOnboarding(startQuickFocus = false) {
                                onFinished(false)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showWhyPermsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showWhyPermsSheet = false },
            sheetState = sheetState,
            containerColor = CardDark,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Is it safe to grant these permissions?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(12.dp))
                PermissionTrustRow("100% On-Device Blocker", "All screen-time & app blocking rules stay locally on your phone.")
                PermissionTrustRow("Zero Data Selling", "FocusGuard never reads personal messages, passwords, or private media.")
                PermissionTrustRow("Built for Students", "Permissions only power app blocking, Shorts detection, and your floating focus timer.")
                Spacer(modifier = Modifier.height(18.dp))
                WhiteContinueButton("Got it", enabled = true) { showWhyPermsSheet = false }
            }
        }
    }
}

@Composable
private fun PermissionTrustRow(title: String, desc: String) {
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Default.Shield, null, tint = GuardGreen, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(desc, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun StepGuardyIntro(
    isSpeaking: Boolean,
    speechPulse: Float,
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit
) {
    var phase by remember { mutableIntStateOf(0) }
    var typedText by remember { mutableStateOf("") }
    val line1 = "Hi, I'm Guardy. I'll help you stay focused on your studies!"
    val line2 = "Let's answer a few questions before we focus!"

    LaunchedEffect(phase) {
        val target = if (phase == 0) line1 else line2
        onSpeak(target)
        typedText = ""
        for (i in 1..target.length) {
            typedText = target.substring(0, i)
            delay(24)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = typedText,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 30.sp
            ),
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        GuardyMascotHead(
            modifier = Modifier.size(260.dp),
            showHalo = true,
            isSpeaking = isSpeaking,
            speechPulse = speechPulse
        )

        WhiteContinueButton(
            text = "Continue",
            enabled = typedText.length >= 12
        ) {
            if (phase == 0) phase = 1 else onContinue()
        }
    }
}

@Composable
private fun MascotQuestionBubble(question: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GuardyMascotHead(modifier = Modifier.size(48.dp), showHalo = false)
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1A1D1B),
            border = BorderStroke(1.dp, Color(0xFF2B302C)),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = question,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun StepChatSelection(
    question: String,
    options: List<String>,
    selected: String,
    onSpeak: (String) -> Unit,
    onSelect: (String) -> Unit,
    onContinue: () -> Unit
) {
    LaunchedEffect(question) { onSpeak(question) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble(question)
            Spacer(modifier = Modifier.height(22.dp))
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEach { option ->
                    OptionCard(
                        label = option,
                        isSelected = selected == option,
                        onClick = { onSelect(option) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        WhiteContinueButton("Continue", enabled = selected.isNotBlank(), onClick = onContinue)
    }
}

@Composable
private fun StepExamPicker(
    query: String,
    exams: List<String>,
    selectedExam: String,
    onSpeak: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectExam: (String) -> Unit,
    onContinue: () -> Unit
) {
    val hints = remember { listOf("Search College exams", "Search Banking exams", "Search NEET, JEE, UPSC...") }
    var hintIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        onSpeak("Which exam are you preparing for?")
        while (true) {
            delay(2200)
            hintIdx = (hintIdx + 1) % hints.size
        }
    }

    val filtered = remember(query, exams) {
        if (query.isBlank()) exams else exams.filter { it.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble("Which exam are you preparing for?")
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(hints[hintIdx], color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = GuardGreen,
                    unfocusedBorderColor = CardBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered) { exam ->
                    OptionCard(
                        label = exam,
                        isSelected = selectedExam == exam,
                        onClick = { onSelectExam(exam) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        WhiteContinueButton("Continue", enabled = selectedExam.isNotBlank(), onClick = onContinue)
    }
}

@Composable
private fun StepMultiProblems(
    options: List<String>,
    selected: Set<String>,
    onSpeak: (String) -> Unit,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) { onSpeak("What problems are you facing due to distractions?") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble("What problems are you facing due to distractions?")
            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { opt ->
                    OptionCard(
                        label = opt,
                        isSelected = selected.contains(opt),
                        onClick = { onToggle(opt) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        WhiteContinueButton("Continue", enabled = selected.isNotEmpty(), onClick = onContinue)
    }
}

@Composable
private fun StepScreenTime(
    options: List<Pair<String, Int>>,
    selectedLabel: String,
    onSpeak: (String) -> Unit,
    onSelect: (String, Int) -> Unit,
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) { onSpeak("What is your screen time?") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble("What is your screen time?")
            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { (label, hrs) ->
                    OptionCard(
                        label = label,
                        isSelected = selectedLabel == label,
                        onClick = { onSelect(label, hrs) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        WhiteContinueButton("Continue", enabled = selectedLabel.isNotBlank(), onClick = onContinue)
    }
}

@Composable
private fun StepCrimsonFunnel(
    subStep: Int,
    uiState: OnboardingUiState,
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit
) {
    val profile = uiState.examProfile
    var animatedCount by remember(subStep) { mutableIntStateOf(0) }

    LaunchedEffect(subStep) {
        if (subStep == 0) {
            onSpeak("${profile.aspirantFormatted} ${profile.funnelHeadline}")
            val target = profile.aspirantCount
            val steps = 28
            for (i in 1..steps) {
                animatedCount = ((target.toLong() * i) / steps).toInt()
                delay(28)
            }
            animatedCount = target
        } else if (subStep == 1) {
            onSpeak("And there are only ${profile.seatsFormatted} ${profile.seatsHeadline}")
        } else if (subStep == 2) {
            onSpeak("And what are your chances of getting selected? Only ${profile.selectionPercent}")
        } else {
            onSpeak("With ${uiState.screenTimeHours} hours of screen time that chance gets even lower")
        }
    }

    val scene = when (subStep) {
        0 -> ParticleStoryScene.INDIA_MAP
        1 -> ParticleStoryScene.SEATS_REMAINING
        else -> ParticleStoryScene.PERCENTAGE_SAND
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val headline = when (subStep) {
            0 -> buildAnnotatedString {
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) {
                    append(profile.aspirantFormatted)
                }
                append(" ${profile.funnelHeadline}")
            }
            1 -> buildAnnotatedString {
                append("And there are only\n")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) {
                    append(profile.seatsFormatted)
                }
                append(" ${profile.seatsHeadline}")
            }
            2 -> buildAnnotatedString {
                append("And what are your chances\nof getting selected?\n")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) {
                    append("Only ${profile.selectionPercent}")
                }
            }
            else -> buildAnnotatedString {
                append("With ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) {
                    append("${uiState.screenTimeHours} hours")
                }
                append(" of screen time\nthat chance gets even lower")
            }
        }

        Text(
            text = headline,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 28.sp,
            modifier = Modifier.padding(top = 12.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            ParticleStoryCanvas(
                scene = scene,
                selectionPercentLabel = profile.selectionPercent,
                lostMonths = uiState.lostMonthsPerYear,
                modifier = Modifier.fillMaxSize()
            )
            if (subStep == 0) {
                Text(
                    text = formatIndianNumber(animatedCount),
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        WhiteContinueButton("Continue", enabled = true, onClick = onContinue)
    }
}

@Composable
private fun StepCrimsonImpact(
    subStep: Int,
    uiState: OnboardingUiState,
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit
) {
    val hrs = uiState.screenTimeHours
    val months = uiState.lostMonthsPerYear
    val scene = when (subStep) {
        0 -> ParticleStoryScene.COMPETITOR_GRADES
        1 -> ParticleStoryScene.OPENING_BOX
        2 -> ParticleStoryScene.CALENDAR_LOSE
        3 -> ParticleStoryScene.PLATFORM_FALL
        else -> ParticleStoryScene.HEAD_BRAIN_DRAIN
    }

    val spoken = when (subStep) {
        0 -> "You are helping your competition get good grades"
        1 -> "But what do you get in return?"
        2 -> "Your $hrs hours daily become $months months a year"
        3 -> "You fall behind your competition"
        else -> "Each scroll blurs your focus and drains your energy"
    }
    LaunchedEffect(subStep) { onSpeak(spoken) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val headline = when (subStep) {
            0 -> buildAnnotatedString {
                append("You are helping your competition\nget good ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) { append("grades") }
            }
            1 -> buildAnnotatedString { append("But what do you get in return?") }
            2 -> buildAnnotatedString {
                append("Your ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) { append("$hrs hours") }
                append(" daily\nbecome ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) { append("$months months") }
                append(" a year")
            }
            3 -> buildAnnotatedString { append("You fall behind your competition") }
            else -> buildAnnotatedString {
                append("Each scroll ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) { append("blurs your focus") }
                append("\nand ")
                withStyle(SpanStyle(color = GuardRed, fontWeight = FontWeight.Bold)) { append("drains your energy") }
            }
        }

        Text(
            text = headline,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 28.sp,
            modifier = Modifier.padding(top = 12.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            ParticleStoryCanvas(
                scene = scene,
                lostMonths = months,
                modifier = Modifier.fillMaxSize()
            )
            if (subStep == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 110.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("A+" to Color(0xFF83F250), "A" to Color(0xFF83F250), "C" to GuardRed, "A+" to Color(0xFF83F250))
                        .forEach { (g, col) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = col.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, col)
                            ) {
                                Text(
                                    text = g,
                                    color = col,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                }
            }
        }

        WhiteContinueButton("Continue", enabled = true, onClick = onContinue)
    }
}

@Composable
private fun StepEmeraldTestimonials(
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) {
        onSpeak("But don't worry, FocusGuard is built to help students stay on top.")
    }

    val cards = remember {
        listOf(
            "Aarav • NEET" to "Cut screen time from 9 hrs to 2 hrs daily. Biology NCERT streaks feel effortless now!",
            "Priya • JEE" to "YouTube Study Mode blocks Shorts automatically while keeping my Physics Wallah lectures open.",
            "Rohan • UPSC" to "Ultra Focus locks distractions during my 2-hour answer writing blocks.",
            "Ananya • Class 12" to "Seeing my study desk animation & daily goal ring keeps me consistent every evening.",
            "Kabir • GATE" to "Zero doom-scrolling at night. Reclaimed 4+ hours every single day!",
            "Meera • Coding" to "The floating timer pill reminds me how much deep-work time is left without breaking flow."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = buildAnnotatedString {
                append("But don't worry, ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) {
                    append("FocusGuard")
                }
                append("\nis built for serious students")
            },
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 29.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(cards) { (author, quote) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xAA0C220A),
                    border = BorderStroke(1.dp, GuardGreen.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(author, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            repeat(5) {
                                Icon(Icons.Default.Star, null, tint = GuardGold, modifier = Modifier.size(13.dp))
                            }
                        }
                        Text(quote, color = Color(0xFFD5EAD0), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        WhiteContinueButton("Continue", enabled = true, onClick = onContinue)
    }
}

@Composable
private fun StepEmeraldMission(
    subStep: Int,
    uiState: OnboardingUiState,
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit
) {
    val profile = uiState.examProfile
    val months = uiState.lostMonthsPerYear
    val scene = when (subStep) {
        0 -> ParticleStoryScene.SHIELD_BRAIN
        1 -> ParticleStoryScene.APP_PADLOCKS
        2 -> ParticleStoryScene.BAR_CHART_REDUCE
        3 -> ParticleStoryScene.CALENDAR_RESTORE
        4 -> ParticleStoryScene.HEAD_BRAIN_RESTORE
        else -> ParticleStoryScene.MOUNTAIN_PEAK
    }

    val spoken = when (subStep) {
        0 -> "FocusGuard is on a mission to protect your brain"
        1 -> "to block your distractions"
        2 -> "to reduce your screen time"
        3 -> "to give you your $months months back"
        4 -> "to restore your study time"
        else -> "So you can stay on top of ${profile.aspirantFormatted} students"
    }
    LaunchedEffect(subStep) { onSpeak(spoken) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val headline = when (subStep) {
            0 -> buildAnnotatedString {
                append("FocusGuard is on a mission\nto ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append("protect your brain") }
            }
            1 -> buildAnnotatedString {
                append("FocusGuard is on a mission\nto ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append("block your distractions") }
            }
            2 -> buildAnnotatedString {
                append("FocusGuard is on a mission\nto ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append("reduce your screen time") }
            }
            3 -> buildAnnotatedString {
                append("FocusGuard is on a mission\nto give you your ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append("$months months") }
                append(" back")
            }
            4 -> buildAnnotatedString {
                append("FocusGuard is on a mission\nto ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append("restore your study time") }
            }
            else -> buildAnnotatedString {
                append("So you can stay on top\nof ")
                withStyle(SpanStyle(color = GuardGreen, fontWeight = FontWeight.Bold)) { append(profile.aspirantFormatted) }
                append(" students")
            }
        }

        Text(
            text = headline,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 28.sp,
            modifier = Modifier.padding(top = 12.dp)
        )

        ParticleStoryCanvas(
            scene = scene,
            lostMonths = months,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        WhiteContinueButton("Continue", enabled = true, onClick = onContinue)
    }
}

@Composable
private fun StepStudyGoalAndSpecial(
    uiState: OnboardingUiState,
    isSpeaking: Boolean,
    speechPulse: Float,
    onSpeak: (String) -> Unit,
    onSelectGoal: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val examTitle = if (uiState.isPreparingExam != false && uiState.selectedExam.isNotBlank()) {
        uiState.selectedExam
    } else {
        "your goals"
    }
    LaunchedEffect(examTitle) {
        onSpeak("Ready to crack $examTitle? What's your daily study goal?")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble("Ready to crack $examTitle? What's your study goal?")
            Spacer(modifier = Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2, 4, 6, 8).forEach { hrs ->
                    OptionCard(
                        label = "$hrs hr",
                        isSelected = uiState.dailyGoalHours == hrs,
                        onClick = { onSelectGoal(hrs) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                GuardyMascotHead(
                    modifier = Modifier.size(110.dp),
                    showHalo = true,
                    isSpeaking = isSpeaking,
                    speechPulse = speechPulse
                )
            }
        }
        WhiteContinueButton("Continue", enabled = uiState.dailyGoalHours > 0, onClick = onContinue)
    }
}

@Composable
private fun StepFirstSchedule(
    selectedSlot: ScheduleSlot?,
    onSpeak: (String) -> Unit,
    onSelectSlot: (ScheduleSlot) -> Unit,
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) { onSpeak("Set up your first study schedule") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MascotQuestionBubble("Set up your first study schedule")
            Spacer(modifier = Modifier.height(14.dp))

            if (selectedSlot != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF10240E),
                    border = BorderStroke(1.5.dp, GuardGreen.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 16.dp)
                    ) {
                        Text(selectedSlot.emoji, fontSize = 36.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${selectedSlot.title} set up!",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = selectedSlot.subtitle,
                            color = GuardGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScheduleSlot.entries.forEach { slot ->
                    val sel = selectedSlot == slot
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (sel) Color(0xFF152712) else CardDark,
                        border = BorderStroke(1.dp, if (sel) GuardGreen else CardBorderDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSlot(slot) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(slot.emoji, fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.title.removeSuffix(" Study"), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(slot.subtitle, color = TextMuted, fontSize = 12.sp)
                            }
                            if (sel) {
                                Icon(Icons.Default.CheckCircle, null, tint = GuardGreen, modifier = Modifier.size(22.dp))
                            } else {
                                RadioButton(
                                    selected = false,
                                    onClick = { onSelectSlot(slot) },
                                    colors = RadioButtonDefaults.colors(unselectedColor = TextMuted)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("You can edit the time later!", color = TextMuted, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))
            WhiteContinueButton("Continue", enabled = selectedSlot != null, onClick = onContinue)
        }
    }
}

@Composable
private fun StepPermissionsWizard(
    uiState: OnboardingUiState,
    isSpeaking: Boolean,
    speechPulse: Float,
    onSpeak: (String) -> Unit,
    onWhyClick: () -> Unit,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    val perms = uiState.permissions

    LaunchedEffect(Unit) {
        onSpeak("We need a few permissions to help you block distractions.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuardyMascotHead(
                    modifier = Modifier.size(56.dp),
                    showHalo = true,
                    isSpeaking = isSpeaking,
                    speechPulse = speechPulse
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1A1D1B),
                    border = BorderStroke(1.dp, Color(0xFF2B302C)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Grant these permissions to keep your study shield active & glitch-free.",
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            PermissionStepRow(
                title = "Usage permission",
                subtitle = "To find distracting apps & track screen time",
                isGranted = perms.hasUsageAccess,
                onAllow = { PermissionHelper.openUsageAccessSettings(context) }
            )
            PermissionStepRow(
                title = "Background permission",
                subtitle = "Keep focus timer & blocker running uninterrupted",
                isGranted = perms.isBatteryIgnored,
                onAllow = { PermissionHelper.openBatteryOptimizationSettings(context) }
            )
            PermissionStepRow(
                title = "Display over other apps",
                subtitle = "Show block screen & floating timer pill over apps",
                isGranted = perms.canDrawOverlays,
                onAllow = { PermissionHelper.openOverlaySettings(context) }
            )
            PermissionStepRow(
                title = "Accessibility Shield",
                subtitle = "Block YouTube Shorts, Reels & Study Mode filter",
                isGranted = perms.isAccessibilityEnabled,
                onAllow = { PermissionHelper.openAccessibilitySettings(context) }
            )
            PermissionStepRow(
                title = "Notification Blocker (Optional)",
                subtitle = "Silence distracting alerts during Ultra Focus",
                isGranted = perms.isNotificationListenerEnabled,
                onAllow = { PermissionHelper.openNotificationListenerSettings(context) }
            )

            if (PermissionHelper.isColorOsOrOppoFamily()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1E2616),
                    border = BorderStroke(1.dp, GuardGreen.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PermissionHelper.openColorOsAutoStartOrAppInfo(context) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, null, tint = GuardGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Oppo / Realme / OnePlus Tip", color = GuardGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Enable Auto-Start & Allow Restricted Settings if Accessibility toggle is locked.", color = TextMuted, fontSize = 11.sp)
                        }
                        Text("Open →", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onWhyClick() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.HelpOutline, null, tint = TextMuted, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Why these permissions? • 100% On-Device Privacy", color = TextMuted, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        WhiteContinueButton(
            text = if (perms.allCoreGranted) "Complete last step" else "Continue anyway",
            enabled = true,
            onClick = onContinue
        )
    }
}

@Composable
private fun PermissionStepRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    onAllow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isGranted) Color(0xFF142411) else CardDark,
        border = BorderStroke(1.dp, if (isGranted) GuardGreen else CardBorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = TextMuted, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (isGranted) {
                Icon(Icons.Default.CheckCircle, null, tint = GuardGreen, modifier = Modifier.size(26.dp))
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    modifier = Modifier.clickable { onAllow() }
                ) {
                    Text(
                        text = "Allow",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepKickoffWithExamPreview(
    uiState: OnboardingUiState,
    authRequired: Boolean,
    onTabChange: (Boolean) -> Unit,
    onFieldChange: (name: String?, email: String?, phone: String?, password: String?, identifier: String?) -> Unit,
    onSpeak: (String) -> Unit,
    onSubmitAuth: (startQuickFocus: Boolean) -> Unit,
    onGoGuest: () -> Unit
) {
    val profile = uiState.examProfile
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(profile.id, uiState.authIsLoginTab) {
        val msg = if (uiState.authIsLoginTab) {
            "Welcome back! Login with your email or phone number and password."
        } else {
            "Create your FocusGuard account to save your ${profile.shortTitle} progress."
        }
        onSpeak(msg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MascotQuestionBubble(
            if (uiState.authIsLoginTab) "Welcome back! Log in to continue"
            else "Create your FocusGuard account"
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Sign Up / Login Toggle Tabs
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardDark,
            border = BorderStroke(1.dp, CardBorderDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                listOf(false to "Sign Up", true to "Login").forEach { (isLogin, title) ->
                    val sel = uiState.authIsLoginTab == isLogin
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) GuardGreen else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onTabChange(isLogin) }
                    ) {
                        Text(
                            text = title,
                            color = if (sel) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!uiState.authIsLoginTab) {
            // Sign Up: Name, Email, Phone Number, Password
            OutlinedTextField(
                value = uiState.userName,
                onValueChange = { onFieldChange(it, null, null, null, null) },
                placeholder = { Text("Full Name", color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = GuardGreen,
                    unfocusedBorderColor = CardBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.authEmail,
                onValueChange = { onFieldChange(null, it, null, null, null) },
                placeholder = { Text("Email Address", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = GuardGreen,
                    unfocusedBorderColor = CardBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.authPhone,
                onValueChange = { onFieldChange(null, null, it, null, null) },
                placeholder = { Text("Phone Number", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = GuardGreen,
                    unfocusedBorderColor = CardBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            // Login: Email or Phone Number
            OutlinedTextField(
                value = uiState.authIdentifier,
                onValueChange = { onFieldChange(null, null, null, null, it) },
                placeholder = { Text("Email or Phone Number", color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = GuardGreen,
                    unfocusedBorderColor = CardBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.authPassword,
            onValueChange = { onFieldChange(null, null, null, it, null) },
            placeholder = { Text("Password", color = TextMuted) },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle password",
                        tint = TextMuted
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardDark,
                unfocusedContainerColor = CardDark,
                focusedBorderColor = GuardGreen,
                unfocusedBorderColor = CardBorderDark,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (!uiState.authError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = uiState.authError,
                color = GuardRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Exam-specific studying animation preview
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0D1810),
            border = BorderStroke(1.dp, GuardGreen.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ExamStudyAnimationCanvas(
                    animType = profile.animType,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(profile.studySceneLabel, color = GuardGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(profile.studySceneSubtitle, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (uiState.isAuthBusy) {
            CircularProgressIndicator(color = GuardGreen)
        } else {
            WhiteContinueButton(
                text = if (uiState.authIsLoginTab) "Login & Start 2m Focus" else "Sign Up & Start 2m Focus",
                enabled = true,
                onClick = { onSubmitAuth(true) }
            )
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = { onSubmitAuth(false) }) {
                Text(
                    text = if (uiState.authIsLoginTab) "Login & Go to Dashboard" else "Sign Up & Go to Dashboard",
                    color = GuardGreen,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            if (!authRequired) {
                TextButton(onClick = onGoGuest) {
                    Text("Continue as Guest", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun OptionCard(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) Color(0xFF152712) else CardDark,
        border = BorderStroke(1.dp, if (isSelected) GuardGreen else CardBorderDark),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(Icons.Default.CheckCircle, null, tint = GuardGreen, modifier = Modifier.size(22.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .padding(1.dp)
                ) {
                    RadioButton(
                        selected = false,
                        onClick = onClick,
                        colors = RadioButtonDefaults.colors(unselectedColor = TextMuted),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WhiteContinueButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF0A0D0A),
            disabledContainerColor = Color(0xFF282B28),
            disabledContentColor = Color(0xFF6B706B)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

private fun formatIndianNumber(n: Int): String {
    val s = n.toString()
    if (s.length <= 3) return s
    val lastThree = s.takeLast(3)
    var rest = s.dropLast(3)
    val parts = mutableListOf<String>()
    while (rest.length > 2) {
        parts.add(0, rest.takeLast(2))
        rest = rest.dropLast(2)
    }
    if (rest.isNotEmpty()) parts.add(0, rest)
    return (parts + lastThree).joinToString(",")
}
