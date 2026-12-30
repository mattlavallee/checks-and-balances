package io.github.mattlavallee.checksandbalances

import android.os.Bundle
import android.view.Menu
import android.view.WindowInsets
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import io.github.mattlavallee.checksandbalances.core.Constants
import io.github.mattlavallee.checksandbalances.core.Preferences
import io.github.mattlavallee.checksandbalances.databinding.ActivityMainBinding
import io.github.mattlavallee.checksandbalances.ui.account.AccountFragment
import io.github.mattlavallee.checksandbalances.ui.account.AccountViewModel
import io.github.mattlavallee.checksandbalances.ui.navigation.FormDispatcher
import io.github.mattlavallee.checksandbalances.ui.navigation.SettingsBottomSheet
import io.github.mattlavallee.checksandbalances.ui.transactions.TransactionViewModel
import io.github.mattlavallee.checksandbalances.ui.utilities.NotificationViewModel
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {
    private val accountViewModel: AccountViewModel by viewModels()
    private val transactionViewModel: TransactionViewModel by viewModels()
    private val notificationViewModel: NotificationViewModel by viewModels()
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val preferences = Preferences(this)
        AppCompatDelegate.setDefaultNightMode(preferences.getTheme())

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.account_overview -> {
                    supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
                    FormDispatcher.launch(supportFragmentManager, Constants.accountViewTag, null)
                }
                R.id.utilities -> {
                    FormDispatcher.launch(supportFragmentManager, Constants.utilitiesViewTag, null)
                }
            }
            true
        }

        supportFragmentManager.addOnBackStackChangedListener { syncToolbarBackArrow() }

        binding.mainAppToolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_settings -> {
                    val settingsBottomSheetMenu: SettingsBottomSheet =
                        supportFragmentManager.findFragmentByTag(Constants.settingsMenuTag) as SettingsBottomSheet?
                            ?: SettingsBottomSheet()
                    val stackCount = supportFragmentManager.backStackEntryCount
                    val currFragment = if (stackCount > 0) supportFragmentManager.getBackStackEntryAt(stackCount - 1) else null
                    val isTransactionFragment = currFragment?.name == Constants.transactionViewTag
                    settingsBottomSheetMenu.setIsTransactionViewVisible(isTransactionFragment)
                    settingsBottomSheetMenu.setMenuDisplayText()
                    settingsBottomSheetMenu.show(supportFragmentManager, Constants.settingsMenuTag)
                    true
                }
                else -> false
            }
        }

        var accountCount = 0
        accountViewModel.getAllAccounts().observe(this, Observer {itList ->
            accountCount = itList.size
        })


        val sixMonthsAgo = Calendar.getInstance()
        sixMonthsAgo.add(Calendar.DAY_OF_YEAR, -185);
        transactionViewModel.autoCleanup(sixMonthsAgo.timeInMillis)

        binding.fab.setOnClickListener {
            val tag: String = if (accountCount > 0) Constants.transactionFormTag else Constants.accountFormTag
            var bundle: Bundle? = null
            if (accountViewModel.activeAccountId.value != null) {
                bundle = Bundle()
                bundle.putInt("transactionId", -1)
                bundle.putInt("accountId", accountViewModel.activeAccountId.value!!)
            }

            FormDispatcher.launch(supportFragmentManager, tag, bundle)
        }

        // Offset FAB upward by half the bottom bar's system-bar padding so it stays
        // vertically centered with the navigation items instead of the full inset height,
        // and keep the fragment container ending cleanly above the BottomNavigationView.
        binding.bottomNavigation.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            binding.fab.translationY = -view.paddingBottom / 2f
            val navParams = binding.navHostFragment.layoutParams as? android.view.ViewGroup.MarginLayoutParams
            if (navParams != null && navParams.bottomMargin != view.height) {
                navParams.bottomMargin = view.height
                binding.navHostFragment.layoutParams = navParams
            }
        }

        syncBottomNavSelection()
        syncToolbarBackArrow()
        syncToolbarTitle()
        supportFragmentManager.addOnBackStackChangedListener {
            syncBottomNavSelection()
            syncToolbarTitle()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                notificationViewModel.notificationEvents.collect { message ->
                    Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
                        .setAnchorView(binding.bottomNavigation)
                        .show()
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.bottom_nav_menu, menu)
        return true
    }

    fun setToolbarTitle(title: CharSequence, subtitle: CharSequence? = null) {
        binding.mainAppToolbar.title = title
        binding.mainAppToolbar.subtitle = subtitle
    }

    private fun syncToolbarTitle() {
        val stackCount = supportFragmentManager.backStackEntryCount
        val activeTag = if (stackCount > 0) {
            supportFragmentManager.getBackStackEntryAt(stackCount - 1).name
        } else {
            Constants.accountViewTag
        }

        when (activeTag) {
            Constants.utilitiesViewTag -> setToolbarTitle(getString(R.string.app_bar_utilities))
            Constants.transactionViewTag -> Unit // Updated by TransactionFragment once the account loads
            else -> setToolbarTitle(getString(R.string.app_name))
        }
    }

    private fun syncBottomNavSelection() {
        val stackCount = supportFragmentManager.backStackEntryCount
        val activeTag = if (stackCount > 0) {
            supportFragmentManager.getBackStackEntryAt(stackCount - 1).name
        } else {
            Constants.accountViewTag
        }

        val itemId = when (activeTag) {
            Constants.utilitiesViewTag -> R.id.utilities
            Constants.accountViewTag,
            Constants.transactionViewTag -> R.id.account_overview
            else -> null
        }

        if (itemId != null) {
            binding.bottomNavigation.menu.findItem(itemId)?.isChecked = true
        }
    }

    private fun syncToolbarBackArrow() {
        val stackCount = supportFragmentManager.backStackEntryCount
        val currFragment = if (stackCount > 0) {
            supportFragmentManager.getBackStackEntryAt(stackCount - 1).name
        } else {
            Constants.accountViewTag
        }
        val showBackArrow = stackCount > 0 && currFragment != Constants.accountViewTag

        if (showBackArrow) {
            binding.mainAppToolbar.setNavigationIcon(R.drawable.ic_arrow_back)
            binding.mainAppToolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        } else {
            binding.mainAppToolbar.navigationIcon = null
            binding.mainAppToolbar.setNavigationOnClickListener { null }
        }
    }
}
