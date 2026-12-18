package io.github.mattlavallee.checksandbalances.ui.currency

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import io.github.mattlavallee.checksandbalances.R
import io.github.mattlavallee.checksandbalances.core.Preferences
import io.github.mattlavallee.checksandbalances.databinding.FragmentCurrencyConverterBinding
import io.github.mattlavallee.checksandbalances.ui.utilities.NotificationViewModel
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

class CurrencyConverterFragment: Fragment() {
    private val currencyViewModel: CurrencyViewModel by activityViewModels()
    private val notificationViewModel: NotificationViewModel by activityViewModels()
    private lateinit var preferences: Preferences
    private lateinit var binding: FragmentCurrencyConverterBinding
    private var availableCurrencyCodes: List<String> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val currencyConverterView = inflater.inflate(R.layout.fragment_currency_converter, container, false)
        binding = FragmentCurrencyConverterBinding.bind(currencyConverterView)
        return currencyConverterView
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val systemBarInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

            // Use whichever is larger at the bottom so the keyboard pushes content up
            // without double-padding the navigation bar when the keyboard is closed
            val bottomPadding = maxOf(imeInsets.bottom, systemBarInsets.bottom)

            v.updatePadding(bottom = bottomPadding)
            windowInsets
        }

        preferences = Preferences(requireActivity())
        if (currencyViewModel.startingCurrency.value == null) {
            preferences.getFromCurrencyCode()?.let {
                currencyViewModel.setCurrencyCode(it, CurrencyViewModel.CurrencyTarget.STARTING)
            }
        }
        preferences.getToCurrencyCode()?.let {
            if (it != currencyViewModel.targetCurrency.value) {
                currencyViewModel.setCurrencyCode(it, CurrencyViewModel.CurrencyTarget.TARGET)
            }
        }

        setupInputFilters()
        currencyViewModel.fetchExchangeRates()

        currencyViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            val visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.loadingOverlay.root.visibility = visibility
            updateForm()
        }

        currencyViewModel.error.observe(viewLifecycleOwner) { errorMessage ->
            if (!errorMessage.isNullOrEmpty()) {
                notificationViewModel.showNotification(errorMessage)
            }
        }

        currencyViewModel.exchangeRates.observe(viewLifecycleOwner) { data ->
            if (data == null || data.currencies.isEmpty()) return@observe

            availableCurrencyCodes = data.currencies.keys.toList().sorted()
            val currentContext = context ?: return@observe

            val fromAdapter = ArrayAdapter(currentContext, android.R.layout.simple_dropdown_item_1line, availableCurrencyCodes)
            binding.fromCurrency.setAdapter(fromAdapter)

            val toAdapter = ArrayAdapter(currentContext, android.R.layout.simple_dropdown_item_1line, availableCurrencyCodes)
            binding.toCurrency.setAdapter(toAdapter)

            setupAutoCompleteSelection(
                binding.fromCurrency,
                currencyViewModel.startingCurrency.value,
                availableCurrencyCodes,
                CurrencyViewModel.CurrencyTarget.STARTING
            )
            setupAutoCompleteSelection(
                binding.toCurrency,
                currencyViewModel.targetCurrency.value,
                availableCurrencyCodes,
                CurrencyViewModel.CurrencyTarget.TARGET
            )

            updateForm()
        }

        // validate after starting price is updated
        binding.currencyStartingValue.doAfterTextChanged {
            updateForm()
        }

        binding.fromCurrency.setOnClickListener {
            binding.fromCurrency.showDropDown()
        }
        binding.toCurrency.setOnClickListener {
            binding.toCurrency.showDropDown()
        }

        binding.fromCurrency.setOnItemClickListener { parent, _, position, _ ->
            val selectedCode = parent.getItemAtPosition(position).toString()
            if (selectedCode != currencyViewModel.startingCurrency.value) {
                currencyViewModel.setCurrencyCode(selectedCode, CurrencyViewModel.CurrencyTarget.STARTING)
                preferences.setFromCurrencyCode(selectedCode)
            }
            updateForm()
        }
        binding.fromCurrency.doAfterTextChanged { editable ->
            val code = editable?.toString()?.uppercase() ?: ""
            if (code.length == 3 && code != currencyViewModel.startingCurrency.value && availableCurrencyCodes.contains(code)) {
                currencyViewModel.setCurrencyCode(code, CurrencyViewModel.CurrencyTarget.STARTING)
                preferences.setFromCurrencyCode(code)
            }
            updateForm()
        }

        binding.toCurrency.setOnItemClickListener { parent, _, position, _ ->
            val selectedCode = parent.getItemAtPosition(position).toString()
            if (selectedCode != currencyViewModel.targetCurrency.value) {
                currencyViewModel.setCurrencyCode(selectedCode, CurrencyViewModel.CurrencyTarget.TARGET)
                preferences.setToCurrencyCode(selectedCode)
                currencyViewModel.fetchExchangeRates()
            }
            updateForm()
        }
        binding.toCurrency.doAfterTextChanged { editable ->
            val code = editable?.toString()?.uppercase() ?: ""
            if ((code.length == 3) && (code != currencyViewModel.targetCurrency.value) && availableCurrencyCodes.contains(code)) {
                currencyViewModel.setCurrencyCode(code, CurrencyViewModel.CurrencyTarget.TARGET)
                preferences.setToCurrencyCode(code)
                currencyViewModel.fetchExchangeRates()
            }
            updateForm()
        }

        updateForm()
    }

    private fun updateForm() {
        val fromCode = binding.fromCurrency.text?.toString()?.trim()?.uppercase() ?: ""

        val symbol = if (fromCode.length == 3) {
            try {
                Currency.getInstance(fromCode)?.getSymbol(Locale.getDefault()) ?: fromCode
            } catch (_: Exception) {
                fromCode
            }
        } else null
        binding.currencyStartingValueContainer.prefixText = symbol

        calculateExchange()
    }

    private fun calculateExchange() {
        val startingValue = binding.currencyStartingValue.text?.toString()?.trim()?.toDoubleOrNull()
        val fromCode = binding.fromCurrency.text?.toString()?.trim()?.uppercase() ?: ""
        val toCode = binding.toCurrency.text?.toString()?.trim()?.uppercase() ?: ""

        if (startingValue == null || fromCode.length != 3 || toCode.length != 3 || currencyViewModel.isLoading.value == true) {
            binding.currencyResult.text = ""
            return
        }

        val exchangeRatesData = currencyViewModel.exchangeRates.value
        val rate = exchangeRatesData?.currencies?.get(fromCode)
        if (rate == null || rate <= 0) {
            notificationViewModel.showNotification("Exchange rate not available for $fromCode to $toCode")
            binding.currencyResult.text = ""
            return
        }

        val convertedAmount = startingValue / rate
        binding.currencyResult.text = formatCurrencyResult(convertedAmount, toCode)
    }

    private fun formatCurrencyResult(amount: Double, currencyCode: String): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance().apply {
                currency = Currency.getInstance(currencyCode)
                maximumFractionDigits = 2
                minimumFractionDigits = 2
            }
            formatter.format(amount)
        } catch (_: Exception) {
            val formattedNumber = String.format(Locale.getDefault(), "%.2f", amount)
            "$formattedNumber $currencyCode"
        }
    }

    private fun setupInputFilters() {
        val currencyCodeFilter = arrayOf(
            InputFilter { source, start, end, _, _, _ ->
                var modified = false
                val sb = StringBuilder()
                for (i in start until end) {
                    val c = source[i]
                    if (c.isLetter()) {
                        val upper = c.uppercaseChar()
                        if (upper != c) {
                            modified = true
                        }
                        sb.append(upper)
                    } else {
                        modified = true
                    }
                }
                if (modified) sb.toString() else null
            },
            InputFilter.LengthFilter(3)
        )

        binding.fromCurrency.filters = currencyCodeFilter
        binding.toCurrency.filters = currencyCodeFilter
    }

    private fun setupAutoCompleteSelection(
        autoCompleteTextView: MaterialAutoCompleteTextView,
        preferredCode: String?,
        currencyCodes: List<String>,
        target: CurrencyViewModel.CurrencyTarget
    ) {
        if (currencyCodes.isEmpty()) return

        val index = getInitialCurrencyIndex(preferredCode, currencyCodes)
        val selectedCode = currencyCodes[index]

        if (autoCompleteTextView.text.toString() != selectedCode) {
            autoCompleteTextView.setText(selectedCode, false)
        }

        if (preferredCode != selectedCode) {
            currencyViewModel.setCurrencyCode(selectedCode, target)
        }
    }

    private fun getCurrencyIndex(code: String?, currencyCodes: List<String>): Int {
        if (code == null) return 0
        val index = currencyCodes.indexOf(code)
        return if (index >= 0) index else 0
    }

    private fun getInitialCurrencyIndex(
        preferredCode: String?,
        currencyCodes: List<String>
    ): Int {
        val preferredCodeIndex = getCurrencyIndex(preferredCode, currencyCodes)
        if (preferredCodeIndex != 0) {
            return preferredCodeIndex
        }

        val localeCurrency = try {
            Currency.getInstance(Locale.getDefault())?.currencyCode
        } catch (_: Exception) {
            null
        }

        return getCurrencyIndex(localeCurrency, currencyCodes)
    }
}