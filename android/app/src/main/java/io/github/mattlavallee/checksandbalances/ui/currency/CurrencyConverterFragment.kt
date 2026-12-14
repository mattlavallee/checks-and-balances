package io.github.mattlavallee.checksandbalances.ui.currency

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import io.github.mattlavallee.checksandbalances.R
import io.github.mattlavallee.checksandbalances.databinding.FragmentCurrencyConverterBinding
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

class CurrencyConverterFragment: Fragment() {
    private val currencyViewModel: CurrencyViewModel by activityViewModels()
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

        setupInputFilters()
        fetchExchangeRates()

        currencyViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) showLoading() else hideLoading()
        }

        currencyViewModel.error.observe(viewLifecycleOwner) { errorMessage ->
            if (!errorMessage.isNullOrEmpty()) {
                Snackbar.make(binding.root, errorMessage, Snackbar.LENGTH_LONG).show()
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

            validateForm()
        }

        // validate after starting price is updated
        binding.currencyStartingValue.doAfterTextChanged {
            validateForm()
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
            }
            validateForm()
        }
        binding.fromCurrency.doAfterTextChanged { editable ->
            val code = editable?.toString()?.uppercase() ?: ""
            if (code.length == 3 && code != currencyViewModel.startingCurrency.value && availableCurrencyCodes.contains(code)) {
                currencyViewModel.setCurrencyCode(code, CurrencyViewModel.CurrencyTarget.STARTING)
            }
            validateForm()
        }

        binding.toCurrency.setOnItemClickListener { parent, _, position, _ ->
            val selectedCode = parent.getItemAtPosition(position).toString()
            if (selectedCode != currencyViewModel.targetCurrency.value) {
                currencyViewModel.setCurrencyCode(selectedCode, CurrencyViewModel.CurrencyTarget.TARGET)
                currencyViewModel.fetchExchangeRates()
            }
            validateForm()
        }
        binding.toCurrency.doAfterTextChanged { editable ->
            val code = editable?.toString()?.uppercase() ?: ""
            if ((code.length == 3) && (code != currencyViewModel.targetCurrency.value) && availableCurrencyCodes.contains(code)) {
                currencyViewModel.setCurrencyCode(code, CurrencyViewModel.CurrencyTarget.TARGET)
                currencyViewModel.fetchExchangeRates()
            }
            validateForm()
        }

        binding.convertButton.setOnClickListener {
            val startingValueText = binding.currencyStartingValue.text?.toString()?.trim() ?: return@setOnClickListener
            val startingValue = startingValueText.toDoubleOrNull() ?: return@setOnClickListener
            val fromCode = binding.fromCurrency.text?.toString()?.trim()?.uppercase() ?: return@setOnClickListener
            val toCode = binding.toCurrency.text?.toString()?.trim()?.uppercase() ?: return@setOnClickListener

            val exchangeRatesData = currencyViewModel.exchangeRates.value
            val rate = exchangeRatesData?.currencies?.get(fromCode)
            if (rate == null || rate <= 0) {
                Snackbar.make(binding.root, "Exchange rate not available for $fromCode to $toCode", Snackbar.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val convertedAmount = startingValue / rate
            binding.currencyResult.text = formatCurrencyResult(convertedAmount, toCode)
        }

        validateForm()
    }

    private fun validateForm() {
        val startingValue = (binding.currencyStartingValue.text?.toString()?.trim() ?: "").toDoubleOrNull()
        val fromCode = binding.fromCurrency.text?.toString()?.trim()?.uppercase() ?: ""
        val toCode = binding.toCurrency.text?.toString()?.trim()?.uppercase() ?: ""
        val isLoading = currencyViewModel.isLoading.value == true

        val symbol = if (fromCode.length == 3) {
            try {
                Currency.getInstance(fromCode)?.getSymbol(Locale.getDefault()) ?: fromCode
            } catch (_: Exception) {
                fromCode
            }
        } else null
        binding.currencyStartingValueContainer.prefixText = symbol

        val isValidStartingValue = startingValue != null && startingValue > 0
        val isValidFromCode = fromCode.length == 3 && availableCurrencyCodes.contains(fromCode)
        val isValidToCode = toCode.length == 3 && availableCurrencyCodes.contains(toCode)
        val currenciesDiffer = fromCode != toCode

        val isFormValid = isValidStartingValue && isValidFromCode && isValidToCode && currenciesDiffer && !isLoading
        binding.convertButton.isEnabled = isFormValid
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

    private fun fetchExchangeRates() {
        currencyViewModel.fetchExchangeRates()
    }

    private fun showLoading() {
        binding.loadingOverlay.root.visibility = View.VISIBLE
        validateForm()
    }

    private fun hideLoading() {
        binding.loadingOverlay.root.visibility = View.GONE
        validateForm()
    }
}