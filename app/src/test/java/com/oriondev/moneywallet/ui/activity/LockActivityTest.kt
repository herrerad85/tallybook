/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView

import androidx.test.core.app.ApplicationProvider

import com.andrognito.patternlockview.PatternLockView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowBiometricManager

import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [LockActivityTest.SystemPrompt::class, LockActivityTest.ClosingScreen::class])
class LockActivityTest {

    companion object {

        private const val PLANTED_TIME = 5L

        private const val OLD = "01258"
        private const val NEW = "03678"
        private const val OTHER = "24678"

        private val SECRETS = listOf(Lock.PIN, Lock.SEQUENCE)
        private val CHANGES_OF_TYPE = Lock.entries.flatMap { from -> (Lock.entries - from).map { to -> from to to } }
    }

    private enum class Lock(val mode: LockMode, val layout: Int, val help: Int, val insert: Int, val insertOld: Int,
                            val create: Int, val wrong: Int, val repeat: Int = 0, val mismatch: Int = 0) {

        PIN(LockMode.PIN, R.id.pin_layout, R.id.pin_help_text_view, R.string.help_insert_pin_code,
                R.string.help_insert_old_pin_code, R.string.help_create_new_pin_code,
                R.string.help_insert_pin_code_failed, R.string.help_verify_created_pin_code,
                R.string.help_verify_created_pin_code_failed),
        SEQUENCE(LockMode.SEQUENCE, R.id.sequence_layout, R.id.sequence_help_text_view, R.string.help_insert_sequence,
                R.string.help_insert_old_sequence, R.string.help_create_new_sequence,
                R.string.help_insert_sequence_failed, R.string.help_verify_created_sequence,
                R.string.help_verify_created_sequence_failed),
        FINGERPRINT(LockMode.FINGERPRINT, R.id.fingerprint_layout, R.id.fingerprint_help_text_view,
                R.string.help_insert_fingerprint, R.string.help_create_fingerprint, R.string.help_create_fingerprint,
                R.string.help_insert_fingerprint_failed)
    }

    /**
     * The biometric prompt of the system, which records each request to show it and hands the
     * answers of a test to the callback the request came with.
     */
    @Implements(BiometricPrompt::class)
    class SystemPrompt {

        companion object {

            val sShown = ArrayList<SystemPrompt>()
        }

        @RealObject
        lateinit var mPrompt: BiometricPrompt

        private lateinit var mExecutor: Executor
        private lateinit var mCallback: BiometricPrompt.AuthenticationCallback

        @Implementation
        fun authenticate(cancel: CancellationSignal, executor: Executor, callback: BiometricPrompt.AuthenticationCallback) {
            mExecutor = executor
            mCallback = callback
            sShown.add(this)
        }

        fun answer(give: BiometricPrompt.AuthenticationCallback.() -> Unit) {
            mExecutor.execute { mCallback.give() }
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /**
     * Keeps the result the screen had when it was finished, which is the one the screen
     * underneath gets.
     */
    @Implements(Activity::class)
    class ClosingScreen : ShadowActivity() {

        var mResult: Int? = null

        @Implementation
        override fun finish() {
            if (mResult == null) {
                mResult = resultCode
            }
            super.finish()
        }
    }

    private lateinit var mApplication: Application
    private lateinit var mSettings: Activity
    private lateinit var mScreen: ActivityController<LockActivity>
    private lateinit var mStoredMode: LockMode
    private var mOpenedAt = 0L
    private val mControllers = ArrayList<ActivityController<LockActivity>>()

    @Before
    fun setUp() {
        mApplication = ApplicationProvider.getApplicationContext()
        mSettings = Robolectric.buildActivity(Activity::class.java).get()
        setFingerprintAvailable(true)
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            controller.close()
        }
        SystemPrompt.sShown.clear()
        setFingerprintAvailable(false)
    }

    @Test
    fun eachStartShowsOnlyTheLayoutOfItsLockAndItsMessage() {
        forEachCase(Lock.entries) { lock ->
            open(lock.mode, unlock())
            assertAsks(lock, lock.insert)
            open(lock.mode, LockActivity.disableLock(mSettings))
            assertAsks(lock, lock.insert)
            open(LockMode.NONE, LockActivity.enableLock(mSettings, lock.mode))
            assertAsks(lock, lock.create)
        }
        forEachCase(CHANGES_OF_TYPE) { (from, to) ->
            open(from.mode, LockActivity.changeMode(mSettings, to.mode))
            assertAsks(from, from.insertOld)
        }
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeKey(mSettings))
            assertAsks(lock, lock.insertOld)
        }
    }

    @Test
    fun aWrongCodeIsRefusedAndTheRightOneUnlocksAndLeavesTheLockAsItWas() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, unlock())

            enter(lock, OTHER)
            assertRefused(lock, lock.wrong)

            enter(lock, OLD)
            assertAccepted(lock.mode, OLD)
        }
    }

    @Test
    fun aWrongCodeIsRefusedAndTheRightOneTurnsTheLockOffAndForgetsTheCode() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.disableLock(mSettings))

            enter(lock, OTHER)
            assertRefused(lock, lock.wrong)

            enter(lock, OLD)
            assertAccepted(LockMode.NONE, null)
        }
    }

    @Test
    fun turningTheLockOnTakesTheSameCodeTwiceAndStartsOverAfterTwoDifferentOnes() {
        forEachCase(SECRETS) { lock ->
            open(LockMode.NONE, LockActivity.enableLock(mSettings, lock.mode))

            mismatchThenStoreTheNewCode(lock)
        }
    }

    @Test
    fun changingTheCodeTakesTheOldOneAndThenTheNewOneTwice() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeKey(mSettings))

            enter(lock, NEW)
            assertRefused(lock, lock.wrong)
            enter(lock, NEW)
            assertRefused(lock, lock.wrong)

            enter(lock, OLD)
            assertAsks(lock, lock.create)
            enter(lock, NEW)
            assertAsks(lock, lock.repeat)
            enter(lock, NEW)
            assertAccepted(lock.mode, NEW)
        }
    }

    @Test
    fun changingTheCodeWithTwoDifferentNewOnesKeepsTheOldOneAndStartsOver() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeKey(mSettings))
            enter(lock, OLD)

            mismatchThenStoreTheNewCode(lock)
        }
    }

    @Test
    fun changingTheTypeTakesTheOldLockAndThenTheNewOne() {
        forEachCase(CHANGES_OF_TYPE) { (from, to) ->
            open(from.mode, LockActivity.changeMode(mSettings, to.mode))

            repeat(2) {
                giveWrong(from)
                assertRefused(from, wrongWhileChangingTheType(from))
            }

            giveRight(from)
            assertAsks(to, to.create)

            if (to == Lock.FINGERPRINT) {
                giveRight(to)
                assertAccepted(to.mode)
            } else {
                enter(to, NEW)
                assertAsks(to, to.repeat)
                enter(to, NEW)
                assertAccepted(to.mode, NEW)
            }
        }
    }

    @Test
    fun changingTheTypeWithTwoDifferentNewCodesKeepsTheOldLockAndStartsOver() {
        forEachCase(CHANGES_OF_TYPE.filter { it.second in SECRETS }) { (from, to) ->
            open(from.mode, LockActivity.changeMode(mSettings, to.mode))
            giveRight(from)

            mismatchThenStoreTheNewCode(to)
        }
    }

    @Test
    fun changingTheTypeToFingerprintAsksForThePromptOnlyAfterTheOldCode() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeMode(mSettings, LockMode.FINGERPRINT))
            enter(lock, OTHER)
            assertEquals(0, SystemPrompt.sShown.size)

            enter(lock, OLD)
            assertEquals(1, SystemPrompt.sShown.size)

            giveWrong(Lock.FINGERPRINT)
            assertRefused(Lock.FINGERPRINT, Lock.FINGERPRINT.wrong)
            cancelPrompt()
            assertRefused(Lock.FINGERPRINT, Lock.FINGERPRINT.wrong)
            tapFingerprintArea()
            assertEquals(2, SystemPrompt.sShown.size)
            giveRight(Lock.FINGERPRINT)
            assertAccepted(LockMode.FINGERPRINT)
        }
    }

    @Test
    fun aRotatedLockScreenStillRefusesAWrongCodeAndTakesTheRightOne() {
        forEachCase(SECRETS) { lock ->
            for ((intent, modeAfter, codeAfter) in listOf(Triple(unlock(), lock.mode, OLD),
                    Triple(LockActivity.disableLock(mSettings), LockMode.NONE, null))) {
                open(lock.mode, intent)

                rotate()
                assertOnlyLayout(lock)
                enter(lock, OTHER)
                assertRefused(lock, lock.wrong)

                rotate()
                enter(lock, OLD)
                assertAccepted(modeAfter, codeAfter)
            }
        }
    }

    @Test
    fun aRotationWhileTheOldCodeIsAskedForStillAsksForTheOldCode() {
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeKey(mSettings))

            rotate()

            assertOnlyLayout(lock)
            repeat(2) {
                enter(lock, NEW)
                assertRefused(lock, lock.wrong)
            }
            enter(lock, OLD)
            assertAsks(lock, lock.create)
        }
    }

    @Test
    fun aRotationWhileTheOldLockIsAskedForStillAsksForTheOldLock() {
        forEachCase(CHANGES_OF_TYPE) { (from, to) ->
            open(from.mode, LockActivity.changeMode(mSettings, to.mode))

            rotate()

            assertOnlyLayout(from)
            repeat(2) {
                giveWrong(from)
                assertRefused(from, wrongWhileChangingTheType(from))
            }
            giveRight(from)
            assertAsks(to, to.create)
        }
    }

    @Test
    fun aRotationBeforeTheNewCodeGoesOnWithTheNewCode() {
        forEachCase(SECRETS) { lock ->
            for (reachTheNewCode in waysToTheNewCode(lock)) {
                reachTheNewCode()

                rotate()

                assertOnlyLayout(lock)
                enter(lock, NEW)
                assertAsks(lock, lock.repeat)
                enter(lock, NEW)
                assertAccepted(lock.mode, NEW)
            }
        }
    }

    @Test
    fun aRotationBeforeTheRepeatStillComparesWithTheFirstEntry() {
        forEachCase(SECRETS) { lock ->
            for (reachTheNewCode in waysToTheNewCode(lock)) {
                reachTheNewCode()
                enter(lock, NEW)
                rotate()
                assertOnlyLayout(lock)
                enter(lock, OTHER)
                assertRefused(lock, lock.mismatch)

                enter(lock, NEW)
                rotate()
                enter(lock, NEW)
                assertAccepted(lock.mode, NEW)
            }
        }
    }

    @Test
    fun aRecognizedFingerprintUnlocksTurnsOffAndTurnsOn() {
        forEachFingerprintStart { modeAfter ->
            assertEquals(1, SystemPrompt.sShown.size)

            giveRight(Lock.FINGERPRINT)

            assertAccepted(modeAfter)
            if (modeAfter == LockMode.NONE) {
                assertNull(PreferenceManager.getCurrentLockCode())
            }
        }
    }

    @Test
    fun aFingerprintThatIsNotRecognizedWritesNothingAndTheSamePromptTakesTheNextOne() {
        forEachFingerprintStart { modeAfter ->
            giveWrong(Lock.FINGERPRINT)
            assertRefused(Lock.FINGERPRINT, Lock.FINGERPRINT.wrong)

            giveRight(Lock.FINGERPRINT)
            assertAccepted(modeAfter)
            assertEquals(1, SystemPrompt.sShown.size)
        }
    }

    @Test
    fun aCancelledPromptWritesNothingAndATapOnTheFingerprintAreaAsksAgain() {
        forEachFingerprintStart { modeAfter ->
            cancelPrompt()
            assertRefused(Lock.FINGERPRINT, Lock.FINGERPRINT.wrong)
            assertEquals(1, SystemPrompt.sShown.size)

            tapFingerprintArea()
            assertEquals(2, SystemPrompt.sShown.size)
            giveRight(Lock.FINGERPRINT)
            assertAccepted(modeAfter)
        }
    }

    @Test
    fun leavingTheScreenAndComingBackAsksForTheFingerprintAgain() {
        forEachFingerprintStart { modeAfter ->
            mScreen.pause()
            SystemPrompt.sShown.last().answer {
                onAuthenticationError(BiometricPrompt.BIOMETRIC_ERROR_CANCELED, "canceled by the system")
            }
            mScreen.stop()
            idle()
            assertEquals(1, SystemPrompt.sShown.size)

            mScreen.start().resume()
            idle()
            assertEquals(2, SystemPrompt.sShown.size)
            assertRefused(Lock.FINGERPRINT, Lock.FINGERPRINT.wrong)
            giveRight(Lock.FINGERPRINT)
            assertAccepted(modeAfter)
        }
    }

    @Test
    fun aFingerprintGivenAfterARotationStillCounts() {
        forEachFingerprintStart { modeAfter ->
            rotate()

            assertOnlyLayout(Lock.FINGERPRINT)
            giveRight(Lock.FINGERPRINT)
            assertAccepted(modeAfter)
        }
        forEachCase(SECRETS) { lock ->
            open(lock.mode, LockActivity.changeMode(mSettings, LockMode.FINGERPRINT))
            enter(lock, OLD)

            rotate()

            assertOnlyLayout(Lock.FINGERPRINT)
            giveRight(Lock.FINGERPRINT)
            assertAccepted(LockMode.FINGERPRINT)
        }
    }

    @Test
    fun withoutAUsableFingerprintThereIsNoPromptAndTheLockStays() {
        setFingerprintAvailable(false)
        forEachFingerprintStart {
            assertRefused(Lock.FINGERPRINT, R.string.help_fingerprint_not_initialized)

            tapFingerprintArea()

            assertRefused(Lock.FINGERPRINT, R.string.help_fingerprint_not_initialized)
            assertEquals(0, SystemPrompt.sShown.size)
        }
    }

    @Test
    fun thePromptTakesOnlyAStrongBiometricAndNamesTheAppAndItsCancelButton() {
        open(LockMode.FINGERPRINT, unlock())

        val prompt = SystemPrompt.sShown.single().mPrompt

        assertEquals(BiometricManager.Authenticators.BIOMETRIC_STRONG, prompt.allowedAuthenticators)
        assertEquals(mApplication.getString(R.string.app_name), prompt.title)
        assertEquals(mApplication.getString(android.R.string.cancel), prompt.negativeButtonText)
    }

    @Test
    fun backFromTheLockScreenIsACancelAndDoesNotCountAsAnUnlock() {
        forEachCase(Lock.entries) { lock ->
            open(lock.mode, unlock())
            giveWrong(lock)

            mScreen.get().onBackPressedDispatcher.onBackPressed()
            idle()

            assertTrue(mScreen.get().isFinishing)
            assertEquals(Activity.RESULT_CANCELED, shadowOf(mScreen.get()).resultCode)
            assertNothingWritten()
        }
    }

    private fun <T> forEachCase(cases: Iterable<T>, check: (T) -> Unit) {
        for (case in cases) {
            try {
                check(case)
            } catch (e: Throwable) {
                throw AssertionError("$case: $e", e)
            }
        }
    }

    private fun forEachFingerprintStart(check: (LockMode) -> Unit) {
        forEachCase(listOf("unlock", "turn off", "turn on")) { start ->
            when (start) {
                "unlock" -> open(LockMode.FINGERPRINT, unlock())
                "turn off" -> open(LockMode.FINGERPRINT, LockActivity.disableLock(mSettings))
                else -> open(LockMode.NONE, LockActivity.enableLock(mSettings, LockMode.FINGERPRINT))
            }
            check(if (start == "turn off") LockMode.NONE else LockMode.FINGERPRINT)
        }
    }

    private fun waysToTheNewCode(lock: Lock): List<() -> Unit> {
        return listOf({
            open(LockMode.NONE, LockActivity.enableLock(mSettings, lock.mode))
        }, {
            open(lock.mode, LockActivity.changeKey(mSettings))
            enter(lock, OLD)
        }) + (Lock.entries - lock).map { from ->
            {
                open(from.mode, LockActivity.changeMode(mSettings, lock.mode))
                giveRight(from)
            }
        }
    }

    private fun mismatchThenStoreTheNewCode(lock: Lock) {
        enter(lock, NEW)
        assertAsks(lock, lock.repeat)
        enter(lock, OTHER)
        assertRefused(lock, lock.mismatch)

        enter(lock, NEW)
        assertAsks(lock, lock.repeat)
        enter(lock, NEW)
        assertAccepted(lock.mode, NEW)
    }

    private fun wrongWhileChangingTheType(from: Lock): Int {
        return if (from == Lock.FINGERPRINT) from.wrong else R.string.help_insert_pin_code_failed
    }

    private fun unlock(): Intent {
        return Intent(mApplication, LockActivity::class.java)
    }

    private fun open(storedMode: LockMode, intent: Intent) {
        SystemPrompt.sShown.clear()
        mStoredMode = storedMode
        PreferenceManager.setCurrentLockMode(storedMode)
        PreferenceManager.setCurrentLockCode(storedCode())
        PreferenceManager.setLastLockTime(PLANTED_TIME)
        mOpenedAt = System.currentTimeMillis()
        mScreen = Robolectric.buildActivity(LockActivity::class.java, intent)
        mControllers.add(mScreen)
        mScreen.setup()
        idle()
    }

    private fun storedCode(): String? {
        return if (mStoredMode == LockMode.NONE) null else OLD
    }

    private fun rotate() {
        mScreen.recreate()
        idle()
    }

    private fun giveRight(lock: Lock) {
        if (lock == Lock.FINGERPRINT) {
            SystemPrompt.sShown.last().answer { onAuthenticationSucceeded(null) }
        } else {
            enter(lock, OLD)
        }
    }

    private fun giveWrong(lock: Lock) {
        if (lock == Lock.FINGERPRINT) {
            SystemPrompt.sShown.last().answer { onAuthenticationFailed() }
        } else {
            enter(lock, OTHER)
        }
    }

    private fun cancelPrompt() {
        SystemPrompt.sShown.last().answer {
            onAuthenticationError(BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, "canceled by the user")
        }
    }

    private fun tapFingerprintArea() {
        val area = mScreen.get().findViewById<View>(R.id.fingerprint_layout)
        assertTrue("the fingerprint area is shown", area.isShown)
        area.performClick()
        idle()
    }

    private fun enter(lock: Lock, code: String) {
        if (lock == Lock.PIN) {
            typePin(code)
        } else {
            drawSequence(code)
        }
    }

    private fun typePin(code: String) {
        val keypad = mScreen.get().findViewById<View>(R.id.pin_lock_view)
        for (digit in code) {
            val keys = ArrayList<View>()
            keypad.findViewsWithText(keys, digit.toString(), View.FIND_VIEWS_WITH_TEXT)
            assertTrue("the key $digit is shown", keys.single().isShown)
            keys.single().performClick()
            idle()
        }
    }

    private fun drawSequence(code: String) {
        val dots = mScreen.get().findViewById<PatternLockView>(R.id.pattern_lock_view)
        assertTrue("the dots are shown", dots.isShown)
        val cellWidth = dots.width / dots.dotCount.toFloat()
        val cellHeight = dots.height / dots.dotCount.toFloat()
        val touched = code.map { it.digitToInt() }
        val actions = listOf(MotionEvent.ACTION_DOWN) + touched.drop(1).map { MotionEvent.ACTION_MOVE } +
                MotionEvent.ACTION_UP
        for ((action, dot) in actions.zip(touched + touched.last())) {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now, now, action, (dot % dots.dotCount + 0.5f) * cellWidth,
                    (dot / dots.dotCount + 0.5f) * cellHeight, 0)
            dots.dispatchTouchEvent(event)
            event.recycle()
        }
        idle()
    }

    private fun assertAsks(lock: Lock, message: Int) {
        assertStaysOpen(lock, message)
        if (lock == Lock.SEQUENCE) {
            assertEquals("dots left drawn", 0,
                    mScreen.get().findViewById<PatternLockView>(R.id.pattern_lock_view).pattern.size)
        }
    }

    private fun assertRefused(lock: Lock, message: Int) {
        assertStaysOpen(lock, message)
        if (lock == Lock.SEQUENCE) {
            assertEquals("the sequence is drawn as wrong", PatternLockView.PatternViewMode.WRONG,
                    mScreen.get().findViewById<PatternLockView>(R.id.pattern_lock_view).patternViewMode)
        }
    }

    private fun assertStaysOpen(lock: Lock, message: Int) {
        assertFalse("the screen closed", mScreen.get().isFinishing)
        assertOnlyLayout(lock)
        assertEquals(mApplication.getString(message), mScreen.get().findViewById<TextView>(lock.help).text.toString())
        assertNothingWritten()
    }

    private fun assertOnlyLayout(lock: Lock) {
        assertEquals(listOf(lock), Lock.entries.filter { mScreen.get().findViewById<View>(it.layout).isShown })
    }

    private fun assertAccepted(modeAfter: LockMode, codeAfter: String?) {
        assertAccepted(modeAfter)
        assertEquals("stored code", codeAfter, PreferenceManager.getCurrentLockCode())
    }

    private fun assertAccepted(modeAfter: LockMode) {
        assertTrue("the screen is still open", mScreen.get().isFinishing)
        assertEquals("result", Activity.RESULT_OK, Shadow.extract<ClosingScreen>(mScreen.get()).mResult)
        assertEquals("stored mode", modeAfter, PreferenceManager.getCurrentLockMode())
        val time = PreferenceManager.getLastLockTime()
        assertTrue("time of the unlock was $time", time in mOpenedAt..System.currentTimeMillis())
    }

    private fun assertNothingWritten() {
        assertEquals("stored mode", mStoredMode, PreferenceManager.getCurrentLockMode())
        assertEquals("stored code", storedCode(), PreferenceManager.getCurrentLockCode())
        assertEquals("time of the last unlock", PLANTED_TIME, PreferenceManager.getLastLockTime())
    }

    private fun setFingerprintAvailable(available: Boolean) {
        val manager = mApplication.getSystemService(BiometricManager::class.java)
        Shadow.extract<ShadowBiometricManager>(manager).setCanAuthenticate(available)
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }
}
