package io.github.mattlavallee.checksandbalances.ui.transactions

import android.content.SharedPreferences
import android.content.res.Resources
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import io.github.mattlavallee.checksandbalances.MainActivity
import io.github.mattlavallee.checksandbalances.R
import io.github.mattlavallee.checksandbalances.core.Constants
import io.github.mattlavallee.checksandbalances.core.FormatUtils
import io.github.mattlavallee.checksandbalances.core.Preferences
import io.github.mattlavallee.checksandbalances.core.adapters.TransactionAdapter
import io.github.mattlavallee.checksandbalances.database.entities.Tag
import io.github.mattlavallee.checksandbalances.database.entities.TransactionWithTags
import io.github.mattlavallee.checksandbalances.databinding.FragmentTransactionBinding
import io.github.mattlavallee.checksandbalances.ui.account.AccountViewModel
import io.github.mattlavallee.checksandbalances.ui.navigation.FormDispatcher
import kotlin.collections.ArrayList

class TransactionFragment: Fragment() {
    private val transactionViewModel: TransactionViewModel by activityViewModels()
    private val accountViewModel: AccountViewModel by activityViewModels()
    private lateinit var binding: FragmentTransactionBinding
    private lateinit var preferences: Preferences
    private var accountId: Int? = null
    private lateinit var transactionAdapter: TransactionAdapter
    private val listener: SharedPreferences.OnSharedPreferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener {_, key ->
        if (key == "transactionSort") {
            transactionAdapter.setSortField(preferences.getTransactionSortField())
        } else if (key == "positiveColor" || key == "negativeColor") {
            transactionAdapter.notifyItemRangeChanged(0, transactionAdapter.itemCount)
        }
    }

    private var accountName: String = ""
    private var totalBalance: Double = 0.0
    private var accountStartingBalance: Double = 0.0
    private var allTransactions: ArrayList<TransactionWithTags> = ArrayList()
    private var selectedFilterId: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_transaction, container, false)
        binding = FragmentTransactionBinding.bind(root)
        preferences = Preferences(requireActivity())
        transactionAdapter = TransactionAdapter(preferences, ::onEditTransaction, ::onArchiveTransaction, ::onDeleteTransaction)

        accountId = arguments?.getInt("accountId")
        accountViewModel.activeAccountId.value = accountId

        transactionViewModel.getAccount(accountId!!).observe(viewLifecycleOwner) { account ->
            this.accountName = account.name
            this.accountStartingBalance = account.startingBalance
            binding.transactionSummary.transactionSummaryTotal.text = FormatUtils.currencyFormat().format(this.accountStartingBalance + this.totalBalance)
            binding.transactionEmptyContainer.emptyTransactionMessage.text = getString(R.string.fragment_transaction_empty_message, this.accountName)
            (activity as? MainActivity)?.setToolbarTitle(
                title = account.name,
                subtitle = account.description?.takeIf { it.isNotBlank() }
            )
        }
        transactionViewModel.getTransactionsForAccount(accountId!!).observe(viewLifecycleOwner) { itList ->
            this.allTransactions = ArrayList()
            itList.mapTo(this.allTransactions) {
                TransactionWithTags(it.transaction, it.tags)
            }
            this.applyFilterToTransactions()
            transactionAdapter.setSortField(preferences.getTransactionSortField())

            val allTags: ArrayList<Tag> = ArrayList()
            this.totalBalance = 0.0
            this.allTransactions.forEach {
                this.totalBalance += it.transaction.amount
                allTags += it.tags
            }
            val uniqueTags: List<Tag> = listOf(Tag(0, "All", true)) + allTags.distinct().sortedBy {it.name}
            if (uniqueTags.none {it.tagId == selectedFilterId}) {
                this.selectedFilterId = 0
            }
            binding.transactionFilterChipGroup.removeAllViews()
            val tagInflater = LayoutInflater.from(requireContext())
            uniqueTags.forEach{ tag ->
                val chip = tagInflater.inflate(R.layout.layout_transaction_filter_tag, binding.transactionFilterChipGroup, false) as Chip
                chip.text = tag.name
                chip.id = tag.tagId
                chip.isCheckable = true
                chip.isChecked = tag.tagId == selectedFilterId
                binding.transactionFilterChipGroup.addView(chip)
            }

            binding.transactionSummary.transactionSummaryTotal.text = FormatUtils.currencyFormat().format(this.accountStartingBalance + this.totalBalance)
            binding.transactionSummary.transactionSummaryEntryTotal.text = resources.getQuantityString(
                R.plurals.fragment_transaction_summary_entries,
                this.allTransactions.size,
                this.allTransactions.size
            )
            val emptyMessageVisibility = if (itList.isNotEmpty()) View.GONE else View.VISIBLE
            binding.transactionEmptyContainer.root.visibility = emptyMessageVisibility
        }

        binding.transactionFilterChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val newFilterId = checkedIds.firstOrNull() ?: 0
            if (newFilterId == selectedFilterId) return@setOnCheckedStateChangeListener
            this.selectedFilterId = newFilterId
            this.applyFilterToTransactions()
        }

        binding.transactionEmptyContainer.createTransactionButton.setOnClickListener { onNewTransaction() }

        binding.transactionRecyclerView.layoutManager = LinearLayoutManager(context, RecyclerView.VERTICAL, false)
        binding.transactionRecyclerView.setHasFixedSize(true)
        binding.transactionRecyclerView.adapter = transactionAdapter

        return root
    }

    private fun applyFilterToTransactions() {
        val filteredTransactions = if (this.selectedFilterId == 0) {
            this.allTransactions
        } else {
            ArrayList(this.allTransactions.filter { transaction ->
                transaction.tags.any { it.tagId == selectedFilterId }
            })
        }
        transactionAdapter.setData(filteredTransactions)
    }

    private fun onNewTransaction() {
        FormDispatcher.launch(requireActivity().supportFragmentManager, Constants.transactionFormTag, null)
    }

    private fun onEditTransaction(transactionId: Int) {
        val bundle = Bundle()
        bundle.putInt("transactionId", transactionId)
        bundle.putInt("accountId", accountId!!)

        FormDispatcher.launch(requireActivity().supportFragmentManager, Constants.transactionFormTag, bundle)
    }

    fun deleteTransactions() {
        transactionViewModel.archiveAll(accountId!!)
    }

    private fun onArchiveTransaction(transactionId: Int) {
        transactionViewModel.archive(transactionId)
    }

    private fun onDeleteTransaction(transactionId: Int) {
        transactionViewModel.delete(transactionId)
    }

    override fun onResume() {
        super.onResume()
        preferences.preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onPause() {
        super.onPause()
        preferences.preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }
}
