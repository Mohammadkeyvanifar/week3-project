package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.Member
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.ui.components.NumberInput
import com.mse.expensesplit.ui.components.PrimaryButton
import com.mse.expensesplit.ui.components.SecondaryButton
import com.mse.expensesplit.ui.components.SelectInput
import com.mse.expensesplit.ui.components.TextInput
import com.mse.expensesplit.ui.theme.Dimens
import com.mse.expensesplit.ui.theme.ExpenseSplitTheme
import java.text.NumberFormat
import java.util.Locale

/**
 * One open group: its members, the add-expense form, and the receipt.
 * Opened by tapping a group row on the home list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    groupId: String
) {
    val group = GroupStore.groupById(groupId)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(title = { Text(group?.name ?: "گروه") })
            }
        ) { padding ->
            if (group == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("گروه پیدا نشد", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                GroupContent(
                    group = group,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
        }
    }
}

/**
 * Everything below the app bar: the members section, the expense form, and
 * the receipt with the settlement result.
 */
@Composable
private fun GroupContent(
    group: Group,
    modifier: Modifier = Modifier
) {
    val members = group.members

    // Every draft value and error is keyed on the group id, so switching to
    // another group always starts from a clean form.
    val formKey = group.id
    var memberName by rememberSaveable(formKey) { mutableStateOf("") }
    var memberError by remember(formKey) { mutableStateOf<String?>(null) }

    var expenseTitle by rememberSaveable(formKey) { mutableStateOf("") }
    var expenseAmount by rememberSaveable(formKey) { mutableStateOf("") }
    var payerName by rememberSaveable(formKey) { mutableStateOf("") }
    var participantIds by remember(formKey) { mutableStateOf(emptySet<String>()) }

    var titleError by remember(formKey) { mutableStateOf<String?>(null) }
    var amountError by remember(formKey) { mutableStateOf<String?>(null) }
    var payerError by remember(formKey) { mutableStateOf<String?>(null) }
    var participantsError by remember(formKey) { mutableStateOf<String?>(null) }

    val onAddMember = {
        val trimmed = memberName.trim()
        val validationError = when {
            trimmed.isEmpty() -> "نام عضو را وارد کنید."
            members.any { it.name.equals(trimmed, ignoreCase = true) } ->
                "عضوی با این نام قبلاً اضافه شده است."
            else -> null
        }
        memberError = validationError
        if (validationError == null) {
            GroupStore.addMember(group.id, trimmed)
            memberName = ""
        }
    }

    val onToggleParticipant: (String) -> Unit = { id ->
        participantIds = if (id in participantIds) participantIds - id else participantIds + id
        participantsError = null
    }

    val onSubmit = {
        val trimmedTitle = expenseTitle.trim()
        val parsedAmount = expenseAmount.toLongOrNull()
        val payer = members.firstOrNull { it.name == payerName }

        val titleIssue = if (trimmedTitle.isEmpty()) "عنوان خرج را وارد کنید." else null
        val amountIssue = if (expenseAmount.isBlank()) {
            "مبلغ را وارد کنید."
        } else if (parsedAmount == null) {
            "مبلغ واردشده معتبر نیست."
        } else if (parsedAmount <= 0L) {
            "مبلغ باید بیشتر از صفر باشد."
        } else {
            null
        }
        val payerIssue = when {
            payerName.isBlank() -> "پرداختکننده را انتخاب کنید."
            payer == null -> "پرداختکننده باید از اعضای همین گروه باشد."
            else -> null
        }
        val participantsIssue =
            if (participantIds.isEmpty()) "حداقل یک سهمگیرنده انتخاب کنید." else null

        titleError = titleIssue
        amountError = amountIssue
        payerError = payerIssue
        participantsError = participantsIssue

        if (titleIssue == null && amountIssue == null && payerIssue == null && participantsIssue == null) {
            GroupStore.addExpense(
                groupId = group.id,
                expense = Expense(
                    title = trimmedTitle,
                    amount = parsedAmount!!,
                    paidById = payer!!.id,
                    participantIds = participantIds.toList()
                )
            )
            expenseTitle = ""
            expenseAmount = ""
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
    ) {
        item {
            MembersSection(
                members = members,
                memberName = memberName,
                onMemberNameChange = {
                    memberName = it
                    memberError = null
                },
                error = memberError,
                onAddMember = onAddMember
            )
        }
        item {
            AddExpenseSection(
                members = members,
                title = expenseTitle,
                onTitleChange = {
                    expenseTitle = it
                    titleError = null
                },
                amount = expenseAmount,
                onAmountChange = {
                    expenseAmount = it
                    amountError = null
                },
                payerName = payerName,
                onPayerSelected = {
                    payerName = it
                    payerError = null
                },
                participantIds = participantIds,
                onToggleParticipant = onToggleParticipant,
                titleError = titleError,
                amountError = amountError,
                payerError = payerError,
                participantsError = participantsError,
                onSubmit = onSubmit
            )
        }
        item {
            ReceiptSection(group = group)
        }
    }
}

/**
 * Members of the group plus the input used to add a new one.
 */
@Composable
private fun MembersSection(
    members: List<Member>,
    memberName: String,
    onMemberNameChange: (String) -> Unit,
    error: String?,
    onAddMember: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)) {
        Text("اعضا", style = MaterialTheme.typography.titleMedium)

        if (members.isEmpty()) {
            Text(
                text = "هنوز عضوی اضافه نشده است. برای شروع، نام اعضای گروه را وارد کنید.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            members.forEach { member ->
                MemberRow(name = member.name)
            }
        }

        TextInput(
            label = "نام عضو",
            value = memberName,
            onValueChange = onMemberNameChange
        )
        error?.let { FieldError(it) }

        SecondaryButton(
            text = "افزودن عضو",
            onClick = onAddMember,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MemberRow(name: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(
                horizontal = Dimens.spacingMd,
                vertical = Dimens.spacingSm
            )
        )
    }
}

/**
 * The add-expense form. It stays disabled until the group has at least one
 * member, because the payer must come from the current group.
 */
@Composable
private fun AddExpenseSection(
    members: List<Member>,
    title: String,
    onTitleChange: (String) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit,
    payerName: String,
    onPayerSelected: (String) -> Unit,
    participantIds: Set<String>,
    onToggleParticipant: (String) -> Unit,
    titleError: String?,
    amountError: String?,
    payerError: String?,
    participantsError: String?,
    onSubmit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)
        ) {
            Text("افزودن خرج", style = MaterialTheme.typography.titleMedium)

            if (members.isEmpty()) {
                Text(
                    text = "برای ثبت خرج، ابتدا اعضای گروه را اضافه کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                TextInput(
                    label = "عنوان خرج",
                    value = title,
                    onValueChange = onTitleChange
                )
                titleError?.let { FieldError(it) }

                NumberInput(
                    label = "مبلغ (تومان)",
                    value = amount,
                    onValueChange = onAmountChange
                )
                amountError?.let { FieldError(it) }

                SelectInput(
                    label = "پرداخت‌کننده",
                    options = members.map { it.name },
                    selectedOption = payerName.ifBlank { null },
                    onOptionSelected = onPayerSelected
                )
                payerError?.let { FieldError(it) }

                Text("سهم‌گیرندگان", style = MaterialTheme.typography.labelLarge)
                members.forEach { member ->
                    ParticipantRow(
                        name = member.name,
                        checked = member.id in participantIds,
                        onToggle = { onToggleParticipant(member.id) }
                    )
                }
                participantsError?.let { FieldError(it) }

                PrimaryButton(
                    text = "ثبت خرج",
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ParticipantRow(
    name: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(text = name, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun FieldError(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error
    )
}

/**
 * Receipt of the saved expenses: the list, the total, and who should pay whom.
 * Built only from saved expenses and [SettlementCalculator.calculateTransfers].
 */
@Composable
private fun ReceiptSection(
    group: Group,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)
    ) {
        Text("رسید", style = MaterialTheme.typography.titleMedium)

        if (group.expenses.isEmpty()) {
            Text(
                text = "هزینه‌ای ثبت نشده است.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        val nameById = group.members.associate { it.id to it.name }

        group.expenses.forEach { expense ->
            ExpenseRow(
                title = expense.title,
                amount = expense.amount,
                payerName = nameById[expense.paidById] ?: UNKNOWN_MEMBER,
                participantNames = expense.participantIds.map { nameById[it] ?: UNKNOWN_MEMBER }
            )
        }

        HorizontalDivider()

        val total = group.expenses.sumOf { it.amount }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("جمع کل", style = MaterialTheme.typography.titleMedium)
            Text(
                text = formatToman(total),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Text("تسویه", style = MaterialTheme.typography.titleMedium)

        val transfers = SettlementCalculator.calculateTransfers(group.members, group.expenses)
        if (transfers.isEmpty()) {
            Text(
                text = "تسویه‌ای لازم نیست.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            transfers.forEach { transfer ->
                TransferRow(
                    fromName = nameById[transfer.fromId] ?: UNKNOWN_MEMBER,
                    toName = nameById[transfer.toId] ?: UNKNOWN_MEMBER,
                    amount = transfer.amount
                )
            }
        }
    }
}

@Composable
private fun ExpenseRow(
    title: String,
    amount: Long,
    payerName: String,
    participantNames: List<String>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatToman(amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "پرداخت‌کننده: $payerName",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "سهم‌گیرندگان: ${
                    participantNames.joinToString("، ").ifEmpty { "—" }
                }",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TransferRow(
    fromName: String,
    toName: String,
    amount: Long
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = "$fromName باید ${formatToman(amount)} به $toName بدهد",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(Dimens.spacingMd)
        )
    }
}

private const val UNKNOWN_MEMBER = "عضو نامشخص"

/**
 * Converts Latin digits to Persian digits. Used for displayed values only;
 * the amount input keeps accepting standard digits.
 */
private fun String.toPersianDigits(): String = map { char ->
    if (char in '0'..'9') '۰' + (char - '0') else char
}.joinToString("")

/**
 * Formats a whole-toman amount for display: Persian digits with the Persian
 * thousands separator, followed by the currency word. e.g. ۹۰٬۰۰۰ تومان
 */
private fun formatToman(amount: Long): String {
    val grouped = NumberFormat.getIntegerInstance(Locale.US)
        .format(amount)
        .replace(',', '٬')
    return "${grouped.toPersianDigits()} تومان"
}

@Preview(name = "Group screen with members", showBackground = true)
@Composable
private fun GroupContentWithMembersPreview() {
    ExpenseSplitTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            GroupContent(
                group = Group(
                    id = "1",
                    name = "سفر شمال",
                    members = listOf(
                        Member(id = "sara", name = "سارا"),
                        Member(id = "ali", name = "علی"),
                        Member(id = "nima", name = "نیما")
                    ),
                    expenses = emptyList()
                )
            )
        }
    }
}

@Preview(name = "Group screen with no members", showBackground = true)
@Composable
private fun GroupContentEmptyPreview() {
    ExpenseSplitTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            GroupContent(
                group = Group(
                    id = "1",
                    name = "سفر شمال",
                    members = emptyList(),
                    expenses = emptyList()
                )
            )
        }
    }
}

@Composable
private fun PreviewRtlSurface(content: @Composable () -> Unit) {
    ExpenseSplitTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface
            ) {
                content()
            }
        }
    }
}

@Preview(name = "Receipt with settlement", showBackground = true, heightDp = 1200)
@Composable
private fun ReceiptWithSettlementPreview() {
    PreviewRtlSurface {
        GroupContent(
            group = Group(
                id = "preview-receipt",
                name = "سفر شمال",
                members = listOf(
                    Member(id = "sara", name = "سارا"),
                    Member(id = "ali", name = "علی"),
                    Member(id = "nima", name = "نیما")
                ),
                expenses = listOf(
                    Expense(
                        id = "taxi",
                        title = "تاکسی",
                        amount = 90_000L,
                        paidById = "sara",
                        participantIds = listOf("sara", "ali", "nima")
                    )
                )
            )
        )
    }
}

@Preview(name = "Receipt with nothing to settle", showBackground = true, heightDp = 1100)
@Composable
private fun ReceiptSettledPreview() {
    PreviewRtlSurface {
        GroupContent(
            group = Group(
                id = "preview-settled",
                name = "کافه",
                members = listOf(
                    Member(id = "sara", name = "سارا"),
                    Member(id = "nima", name = "نیما")
                ),
                expenses = listOf(
                    Expense(
                        id = "museum",
                        title = "بلیت موزه",
                        amount = 45_000L,
                        paidById = "nima",
                        participantIds = listOf("nima")
                    )
                )
            )
        )
    }
}

@Preview(name = "Expense form with errors", showBackground = true, heightDp = 800)
@Composable
private fun ExpenseFormErrorsPreview() {
    PreviewRtlSurface {
        Column(modifier = Modifier.padding(Dimens.ScreenPadding)) {
            AddExpenseSection(
                members = listOf(
                    Member(id = "sara", name = "سارا"),
                    Member(id = "ali", name = "علی")
                ),
                title = "",
                onTitleChange = {},
                amount = "0",
                onAmountChange = {},
                payerName = "",
                onPayerSelected = {},
                participantIds = emptySet(),
                onToggleParticipant = {},
                titleError = "عنوان خرج را وارد کنید.",
                amountError = "مبلغ باید بیشتر از صفر باشد.",
                payerError = "پرداخت‌کننده را انتخاب کنید.",
                participantsError = "حداقل یک سهم‌گیرنده انتخاب کنید.",
                onSubmit = {}
            )
        }
    }
}
