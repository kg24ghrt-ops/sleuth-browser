package com.sleuth.browser

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.appcompat.app.AppCompatActivity
import com.sleuth.browser.browser.BrowserSettings
import com.sleuth.browser.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var setupMode = false
    private var pendingPin: String? = null

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // no PIN set yet — force setup
        if (Sleuth.settings.loginPin.isBlank()) {
            setupMode = true
        } else if (!Sleuth.settings.isLocked) {
            // already unlocked — go straight to the browser
            goToBrowser()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val settings = Sleuth.settings
        setupMode = settings.loginPin.isBlank()

        binding.loginTitle.text = if (setupMode) getString(R.string.login_setup_title) else getString(R.string.login_title)
        binding.loginSubtitle.text = if (setupMode) getString(R.string.login_setup_hint) else getString(R.string.login_locked)
        binding.pinLayout.hint = if (setupMode) getString(R.string.login_setup_hint) else getString(R.string.login_hint)
        binding.btnUnlock.text = if (setupMode) getString(R.string.login_setup_create) else getString(R.string.login_unlock)

        binding.btnUnlock.setOnClickListener {
            val pin = binding.pinInput.text?.toString()?.trim()
            if (pendingPin != null) {
                finishSetup()
            } else if (setupMode) {
                handleSetup(pin)
            } else {
                handleUnlock(pin)
            }
        }

        binding.pinInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO) {
                val pin = binding.pinInput.text?.toString()?.trim()
                if (pendingPin != null) finishSetup()
                else if (setupMode) handleSetup(pin)
                else handleUnlock(pin)
                true
            } else {
                false
            }
        }

        onBackPressedDispatcher.addCallback(object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (Sleuth.settings.isLocked) {
                    moveTaskToBack(true)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun handleSetup(pin: String?) {
        val p = pin.orEmpty()
        if (p.isEmpty() || p.length < 4 || !p.all { it.isDigit() }) {
            showError(getString(R.string.login_error_too_short))
            return
        }
        pendingPin = p
        binding.pinInput.text = null
        binding.pinLayout.hint = getString(R.string.login_setup_confirm)
        binding.loginSubtitle.text = getString(R.string.login_setup_confirm)
        binding.btnUnlock.text = getString(R.string.action_save)
    }

    private fun handleUnlock(pin: String?) {
        if (pin.isNullOrBlank() || pin != Sleuth.settings.loginPin) {
            showError(getString(R.string.login_error_wrong))
            binding.pinInput.text = null
            return
        }
        Sleuth.settings.isLocked = false
        goToBrowser()
    }

    private fun finishSetup() {
        val confirm = binding.pinInput.text?.toString()?.trim()
        if (confirm != pendingPin) {
            showError(getString(R.string.login_error_no_match))
            binding.pinInput.text = null
            pendingPin = null
            binding.pinLayout.hint = getString(R.string.login_setup_hint)
            binding.loginSubtitle.text = getString(R.string.login_setup_hint)
            binding.btnUnlock.text = getString(R.string.login_setup_create)
            return
        }
        pendingPin?.let { pin ->
            Sleuth.settings.loginPin = pin
            Sleuth.settings.isLocked = true
        }
        pendingPin = null
        goToBrowser()
    }

    private fun goToBrowser() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun showError(message: String) {
        binding.loginError.text = message
        binding.loginError.visibility = View.VISIBLE
        binding.pinLayout.error = message
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
