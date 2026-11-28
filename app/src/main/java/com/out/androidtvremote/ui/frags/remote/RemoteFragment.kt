package com.out.androidtvremote.ui.frags.remote

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.out.androidtvremote.App
import com.out.androidtvremote.androidLib.remote.Remotemessage
import com.out.androidtvremote.R
import com.out.androidtvremote.databinding.FragmentRemoteBinding
import com.out.androidtvremote.ui.activities.SearchActivity
import com.out.androidtvremote.views.DpadView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.compareTo
import kotlin.math.abs
import androidx.core.graphics.toColorInt
import com.out.androidtvremote.ui.frags.settings.RemoteLayoutPreference
import com.out.androidtvremote.utils.Constant
import com.out.androidtvremote.utils.CustomQuickApp
import com.out.androidtvremote.utils.Haptics
import com.out.androidtvremote.utils.QuickAccessApps



class RemoteFragment : Fragment(), View.OnClickListener {

    private val TAG = RemoteFragment::class.java.simpleName

    private var _binding: FragmentRemoteBinding? = null

    private val binding get() = _binding!!

    private lateinit var sharedPreferences: SharedPreferences
    private var isTouchpadInvertVertical = false
    private val remoteViewModel: RemoteViewModel by viewModels()

    private var controlMode = 0
    private var isPlaying = true
    private var isMuted = false

    // Added for Preferred Layout Cycle tracking
    private var showingNumpad = false
    private var defaultLayoutPrefs = RemoteLayoutPreference.DEFAULT_LAYOUT

    private var tvKeyboard: TvImeKeyboard? = null
    private var keyboardDialog: androidx.appcompat.app.AlertDialog? = null
    // True while the phone text is changed by code, so the change is not sent to the TV.
    private var suppressTextSync = false
    // Counter of the TV text field the phone text belongs to.
    private var focusedTvField = -1




    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize SharedPreferences
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())




    }

    override fun onResume() {
        super.onResume()
        remoteViewModel.refreshConnection()
        
        // Load preferences
        isTouchpadInvertVertical = sharedPreferences.getBoolean("touchpad_invert_vertical", false)
        defaultLayoutPrefs = sharedPreferences.getString(
            RemoteLayoutPreference.PREF_KEY, RemoteLayoutPreference.DEFAULT_LAYOUT
        ) ?: RemoteLayoutPreference.DEFAULT_LAYOUT

        // Setup the initial layout view correctly
        showingNumpad = false
        if (defaultLayoutPrefs == RemoteLayoutPreference.LAYOUT_DPAD) {
            binding.touchpadCard.visibility = View.GONE
            binding.dpad.visibility = View.VISIBLE
            applyDpadMode(true)
        } else {
            binding.touchpadCard.visibility = View.VISIBLE
            binding.dpad.visibility = View.GONE
            applyDpadMode(false)
        }

        // Wire real TV volume to LiveData as soon as fragment resumes
        remoteViewModel.observeRealVolumeFromTv()   // ← ADD THIS LINE

        setupAppChips()

    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        _binding = FragmentRemoteBinding.inflate(inflater, container, false)
        val root: View = binding.root


        return root
    }


    @RequiresApi(Build.VERSION_CODES.O)
    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAppChips()
        setupModeSelector()
        setupButtonListeners()
        setupVolumeVisualizer()
        setupKeyboard()

        remoteViewModel.isMuted.observe(viewLifecycleOwner) { muted ->
            isMuted = muted
            updateMuteButtonState()
        }

        val touchSlop = ViewConfiguration.get(requireContext()).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var isSwipeInProgress = false


        Constant.remoteConnected.observe(viewLifecycleOwner) { connected ->
            if (connected) {
                remoteViewModel.observeRealVolumeFromTv()
                Constant.remoteConnected.value = false  // reset so it can fire again next connect
            }
        }


        binding.touchpad.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    binding.scrollView.requestDisallowInterceptTouchEvent(true)
//                    touchpadTouchListener?.onTouchpadTouched(true)
                    isSwipeInProgress = false // Reset swipe flag
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.x - startX
                    val deltaY = event.y - startY
                    // Check if the movement is beyond the touch slop
                    if (!isSwipeInProgress && (abs(deltaX) > touchSlop || abs(deltaY) > touchSlop)) {
                        isSwipeInProgress = true // Set swipe flag
                        // Detect swipe direction
                        if (abs(deltaX) > abs(deltaY)) {
                            // Horizontal swipe
                            if (deltaX > 0) {
                                // Right swipe
                                performHaptic(binding.touchpad)
                                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT) }

                            } else {
                                // Left swipe
                                performHaptic(binding.touchpad)
                                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT) }
                            }
                        } else {
                            // Vertical swipe
                            val isSwipeDown = deltaY > 0
                            val sendDown = if (isTouchpadInvertVertical) !isSwipeDown else isSwipeDown
                            if (sendDown) {
                                performHaptic(binding.touchpad)
                                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN) }
                            } else {
                                performHaptic(binding.touchpad)
                                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP) }
                            }
                        }
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val deltaX = event.x - startX
                    val deltaY = event.y - startY
                    // Check if the movement is beyond the touch slop and no swipe detected
                    if (!isSwipeInProgress && abs(deltaX) <= touchSlop && abs(deltaY) <= touchSlop) {
                        // Tap detected - send D-pad center/OK button
                        performHaptic(binding.touchpad)
                        checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER) }
                    }
                    // Reset swipe flag
                    isSwipeInProgress = false
                    // Handle touch up or cancel
                    binding.scrollView.requestDisallowInterceptTouchEvent(false)
                }
            }
            true
        }



        binding.dpad.listener = object : DpadView.DpadListener {
            override fun onUp() {
                performHaptic(binding.dpad)
                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP) }
            }
            override fun onDown() {
                performHaptic(binding.dpad)
                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN) }
            }
            override fun onLeft() {
                performHaptic(binding.dpad)
                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT) }
            }
            override fun onRight() {
                performHaptic(binding.dpad)
                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT) }
            }
            override fun onCenter() {
                performHaptic(binding.dpad)
                checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER) }
            }
        }




    }


    private fun setupModeSelector() {
        binding.modeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                performHaptic(binding.modeToggleGroup)
                when (checkedId) {
                    R.id.toggle_remote -> {
                        binding.layoutRemoteMode.visibility = View.VISIBLE
                        binding.layoutKeyboardMode.visibility = View.GONE
                        binding.layoutPlayerMode.visibility = View.GONE
                        hideSoftKeyboard()
                    }
                    R.id.toggle_keyboard -> {
                        binding.layoutRemoteMode.visibility = View.GONE
                        binding.layoutKeyboardMode.visibility = View.VISIBLE
                        binding.layoutPlayerMode.visibility = View.GONE
                        showLiveSoftKeyboard()
                    }
                    R.id.toggle_player -> {
                        binding.layoutRemoteMode.visibility = View.GONE
                        binding.layoutKeyboardMode.visibility = View.GONE
                        binding.layoutPlayerMode.visibility = View.VISIBLE
                        hideSoftKeyboard()
                    }
                }
            }
        }
    }

    private fun hideSoftKeyboard() {
        val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun showLiveSoftKeyboard() {
        binding.etLiveKeyboard.requestFocus()
        binding.etLiveKeyboard.postDelayed({
            val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(binding.etLiveKeyboard, InputMethodManager.SHOW_IMPLICIT)
        }, 150)
    }

    private fun setupButtonListeners() {
        // Volume controls, in the Remote tab and the Media tab
        val volumeUp = View.OnClickListener {
            performHaptic(it)
            checkConnectionAndExecute {
                remoteViewModel.volumeUp()
            }
        }
        val volumeDown = View.OnClickListener {
            performHaptic(it)
            checkConnectionAndExecute {
                remoteViewModel.volumeDown()
            }
        }
        binding.btnVolUp.setOnClickListener(volumeUp)
        binding.btnVolDown.setOnClickListener(volumeDown)
        binding.btnMediaVolUp.setOnClickListener(volumeUp)
        binding.btnMediaVolDown.setOnClickListener(volumeDown)

        // Center navigation controls
        binding.btnHome.setOnClickListener { 
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_HOME) } 
        }
        binding.btnSettings.setOnClickListener { 
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_BACK) }
        }

        // Apps Button (9-dot menu icon)
        binding.btnApps.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_ALL_APPS) }
        }

        binding.btnVoice.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute {
                if (isVoiceActive) {
                    stopVoiceSession()
                } else {
                    ensureMicPermissionAndStartVoice()
                }
            }
        }

        // Media Player controls (dedicated Media mode)
        binding.btnFasRewind.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_REWIND) }
        }
        binding.btnPlaypause.setOnClickListener {
            performHaptic(it)
            if (isPlaying) {
                checkConnectionAndExecute {
                    keyPress(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_PAUSE)
                }
                binding.btnPlaypause.setIconResource(R.drawable.ic_play)
                isPlaying = false
            } else {
                checkConnectionAndExecute {
                    keyPress(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_PLAY)
                }
                binding.btnPlaypause.setIconResource(R.drawable.ic_pause)
                isPlaying = true
            }
            updatePlayPauseButtonState()
        }
        binding.btnFastForward.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD) }
        }
        binding.btnMediaStop.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute { keyPress(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_STOP) }
        }
        binding.btnMediaMute.setOnClickListener {
            performHaptic(it)
            checkConnectionAndExecute { remoteViewModel.volumeMute() }
            isMuted = !isMuted
            updateMuteButtonState()
        }

        // Keyboard tab: text field, Search and Clear
        binding.btnKbSearch.setOnClickListener {
            performHaptic(it)
            submitTvSearch()
        }
        binding.btnKbClear.setOnClickListener {
            performHaptic(it)
            binding.etLiveKeyboard.text?.clear()
        }

        binding.etLiveKeyboard.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (suppressTextSync) return
                tvKeyboard?.syncText(s?.toString().orEmpty())
            }
        })

        // The phone keyboard shows a Search key. Some keyboards report another action,
        // or only an Enter key event, so treat all of them as Search.
        binding.etLiveKeyboard.setOnEditorActionListener { _, actionId, event ->
            val isAction = actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEND
            val isEnterKey = actionId == EditorInfo.IME_NULL &&
                event?.keyCode == KeyEvent.KEYCODE_ENTER
            when {
                isAction -> {
                    submitTvSearch()
                    true
                }
                // Consume both halves of the Enter key, but submit only once.
                isEnterKey -> {
                    if (event?.action == KeyEvent.ACTION_DOWN) submitTvSearch()
                    true
                }
                else -> false
            }
        }
    }

    /** Presses Enter in the focused TV text field, which runs the search in TV apps. */
    private fun submitTvSearch() {
        checkConnectionAndExecute { tvKeyboard?.sendEnter() }
    }

    private fun performHaptic(view: View) {
        Haptics.keyPress(view.context)
    }

    private fun checkConnectionAndExecute(action: () -> Unit) {
        if (remoteViewModel.hasRemote()) {
            action()
        } else {
            openSearchActivity()
        }
    }

    private fun keyPress(key: Remotemessage.RemoteKeyCode) {
        if (remoteViewModel.hasRemote()) {
            remoteViewModel.sendKey(key)
            Log.d(TAG, "Key pressed: $key")
        } else {
            Log.d(TAG, "androidRemoteTv is null")
        }
    }




    // Track voice state
    private var isVoiceActive = false

    @SuppressLint("MissingPermission")
    private val requestMicPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startVoiceSession()
        } else {
            Toast.makeText(requireContext(), "Microphone permission required for voice", Toast.LENGTH_SHORT).show()
        }
    }

    private fun ensureMicPermissionAndStartVoice() {
        val hasPerm = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPerm) {
            startVoiceSession()
        } else {
            requestMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun startVoiceSession() {
        viewLifecycleOwner.lifecycleScope.launch {
            if (remoteViewModel.hasRemote()) {
                withContext(Dispatchers.IO) {
                    remoteViewModel.getAndroidVTV()?.startVoice()
                }
                isVoiceActive = true
                VoiceButtonAnimator.setActive(
                    button    = binding.btnVoice,
                    rippleView = binding.ivVoiceRipple,
                    active    = true
                )
            } else {
                Toast.makeText(requireContext(), "Could not start voice session", Toast.LENGTH_SHORT).show()
            }
        }
    }


    private fun stopVoiceSession() {
        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                remoteViewModel.getAndroidVTV()?.stopVoice()
            }
            isVoiceActive = false
            VoiceButtonAnimator.setActive(
                button     = binding.btnVoice,
                rippleView = binding.ivVoiceRipple,
                active     = false
            )
        }
    }


    private fun setupVolumeVisualizer() {
        // Volume number is removed as requested by user; speaker icon is displayed instead.
    }

    /** Apply red tint when muted, default grey when unmuted */
    private fun updateMuteButtonState() {
        if (!isAdded || context == null) return
        val color = if (isMuted)
            requireContext().getColor(R.color.btn_state_mute_red)
        else
            requireContext().getColor(R.color.btn_state_default_grey)
        val colorList = android.content.res.ColorStateList.valueOf(color)
        binding.btnMediaMute.iconTint = colorList
    }

    /** Green when playing (isPlaying==true), grey when paused */
    private fun updatePlayPauseButtonState() {
        val color = if (isPlaying)
            requireContext().getColor(R.color.btn_state_active_green)
        else
            requireContext().getColor(R.color.btn_state_default_grey)
        binding.btnPlaypause.iconTint = android.content.res.ColorStateList.valueOf(color)
    }

    private fun updateKeypadButtonState() {
        // Selection state is handled by modeToggleGroup
    }

    private fun setupAppChips() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val apps = QuickAccessApps.getApps(prefs)

        binding.appsContainer.removeAllViews()

        if (apps.isEmpty()) {
            val addChip = Chip(requireContext()).apply {
                text = "+ Add Quick App (Max 3)"
                isClickable = true
                isCheckable = false

                chipBackgroundColor = context.getColorStateList(R.color.chip_background_selector)
                setTextColor(context.getColor(R.color.md_theme_primary))
                chipStrokeWidth = 1f.dpToPx()
                chipStrokeColor = android.content.res.ColorStateList.valueOf(context.getColor(R.color.md_theme_primary))
                chipCornerRadius = 20f.dpToPx()
                textSize = 12f
                chipStartPadding = 12f.dpToPx()
                chipEndPadding = 12f.dpToPx()
                textStartPadding = 6f.dpToPx()
                textEndPadding = 6f.dpToPx()

                setOnClickListener {
                    performHaptic(it)
                    QuickAccessApps.showAddAppDialog(
                        context = requireContext(),
                        prefs = prefs,
                        onSendTestLink = { link ->
                            if (remoteViewModel.hasRemote()) {
                                remoteViewModel.sendAppLink(link)
                            }
                        },
                        onSaved = { setupAppChips() }
                    )
                }
            }
            binding.appsContainer.addView(addChip)
            binding.appsContainer.visibility = View.VISIBLE
            return
        }

        binding.appsContainer.visibility = View.VISIBLE

        apps.forEach { app ->
            val chip = Chip(requireContext()).apply {
                text = app.name
                isClickable = true
                isCheckable = false

                chipBackgroundColor = context.getColorStateList(R.color.chip_background_selector)
                setTextColor(context.getColor(R.color.chip_text_color))
                chipStrokeWidth = 1f.dpToPx()
                chipStrokeColor = context.getColorStateList(R.color.chip_stroke_selector)
                chipCornerRadius = 20f.dpToPx()
                textSize = 12f
                chipStartPadding = 12f.dpToPx()
                chipEndPadding = 12f.dpToPx()
                textStartPadding = 6f.dpToPx()
                textEndPadding = 6f.dpToPx()

                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                setOnClickListener {
                    performHaptic(it)
                    launchCustomApp(app)
                }
                setOnLongClickListener {
                    performHaptic(it)
                    showAppOptionsDialog(app)
                    true
                }
            }
            binding.appsContainer.addView(chip)
        }

        // If fewer than 3 apps, show "+ Add"
        if (apps.size < QuickAccessApps.MAX_APPS) {
            val addChip = Chip(requireContext()).apply {
                text = "+ Add"
                isClickable = true
                isCheckable = false

                chipBackgroundColor = context.getColorStateList(R.color.chip_background_selector)
                setTextColor(context.getColor(R.color.md_theme_primary))
                chipStrokeWidth = 1f.dpToPx()
                chipStrokeColor = android.content.res.ColorStateList.valueOf(context.getColor(R.color.md_theme_primary))
                chipCornerRadius = 20f.dpToPx()
                textSize = 12f
                chipStartPadding = 10f.dpToPx()
                chipEndPadding = 10f.dpToPx()
                textStartPadding = 4f.dpToPx()
                textEndPadding = 4f.dpToPx()

                setOnClickListener {
                    performHaptic(it)
                    QuickAccessApps.showAddAppDialog(
                        context = requireContext(),
                        prefs = prefs,
                        onSendTestLink = { link ->
                            if (remoteViewModel.hasRemote()) {
                                remoteViewModel.sendAppLink(link)
                            }
                        },
                        onSaved = { setupAppChips() }
                    )
                }
            }
            binding.appsContainer.addView(addChip)
        }
    }

    private fun showAppOptionsDialog(app: CustomQuickApp) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(app.name)
            .setMessage("Launch on TV or remove from quick access?")
            .setPositiveButton("Launch") { _, _ -> launchCustomApp(app) }
            .setNegativeButton("Delete") { _, _ ->
                QuickAccessApps.deleteApp(prefs, app.id)
                setupAppChips()
                Toast.makeText(requireContext(), "Removed '${app.name}'", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Cancel", null)
            .show()
    }

    private fun Float.dpToPx(): Float =
        this * resources.displayMetrics.density

    private fun launchCustomApp(app: CustomQuickApp) {
        if (!remoteViewModel.hasRemote()) {
            openSearchActivity()
            return
        }

        val launchUrl = app.getLaunchUrl()
        Log.d(TAG, "Launching custom app: ${app.name} -> $launchUrl")
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                remoteViewModel.sendAppLink(launchUrl)
            } catch (e: Exception) {
                Log.e(TAG, "Error launching app: ${app.name}", e)
            }
        }
    }

    private fun openSearchActivity() {
        startActivity(Intent(requireContext(), SearchActivity::class.java))
        requireActivity().overridePendingTransition(
            R.anim.slide_in_bottom,
            R.anim.slide_out_bottom
        )
    }


    private fun setupKeyboard() {
        // Look up the TV on every send: it may connect or reconnect after this view is created.
        tvKeyboard = TvImeKeyboard { remoteViewModel.getAndroidVTV() }

        // Until the view state is restored, text changes come from Android, not the user.
        suppressTextSync = true

        val app = requireActivity().application as App
        focusedTvField = app.lastFieldCounter

        // The TV reports a text field when it gets focus, and again after edits.
        // Only a new field replaces the phone text, so our own edits are not echoed back.
        app.onImeShowCallback = { text, fieldCounter ->
            activity?.runOnUiThread {
                if (_binding != null && fieldCounter != focusedTvField) {
                    Log.d(TAG, "TV text field focused: field=$fieldCounter")
                    focusedTvField = fieldCounter
                    binding.modeToggleGroup.check(R.id.toggle_keyboard)
                    if (binding.etLiveKeyboard.text?.toString() != text) {
                        setLiveKeyboardText(text)
                    }
                }
            }
        }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // The restored text is what the TV field already holds; do not send it again.
        val restored = _binding?.etLiveKeyboard?.text?.toString().orEmpty()
        tvKeyboard?.resetTo(restored)
        suppressTextSync = false
    }

    /** Shows the TV field's text on the phone without sending it back to the TV. */
    private fun setLiveKeyboardText(text: String) {
        suppressTextSync = true
        binding.etLiveKeyboard.setText(text)
        binding.etLiveKeyboard.setSelection(text.length)
        suppressTextSync = false
        tvKeyboard?.resetTo(text)
    }

    private fun showKeyboardDialog() {
        binding.modeToggleGroup.check(R.id.toggle_keyboard)
    }






    // ── REPLACE onDestroyView() — make sure callbacks are cleared ────────────
    override fun onDestroyView() {
        super.onDestroyView()


        keyboardDialog?.dismiss()
        keyboardDialog = null

        val app = activity?.application as? App
        app?.onImeShowCallback = null
        tvKeyboard?.close()
        tvKeyboard = null

        _binding = null
    }

    override fun onDestroy() {

        super.onDestroy()
    }

    override fun onClick(view: View?) {
        // Mode switching is handled by modeToggleGroup
    }







    /**
     * Toggles the hero card's visual appearance.
     * When D-pad is active: transparent background, no stroke, no elevation — card is invisible.
     * When touchpad/numpad is active: restore normal card surface styling.
     */
    private fun applyDpadMode(isDpad: Boolean) {
        val card = binding.heroCard
        if (isDpad) {
            // Strip all card chrome so nothing is visible around the D-pad
            card.setCardBackgroundColor(
                android.graphics.Color.TRANSPARENT
            )
            card.strokeWidth = 0
            card.cardElevation = 0f
        } else {
            // Restore normal surface card styling
            val surfaceColor = com.google.android.material.color.MaterialColors.getColor(
                card,
                com.google.android.material.R.attr.colorSurfaceContainerLow
            )
            card.setCardBackgroundColor(surfaceColor)
            card.strokeWidth = resources.displayMetrics.density.toInt() // 1 dp
            card.cardElevation = 0f
        }
    }
}
