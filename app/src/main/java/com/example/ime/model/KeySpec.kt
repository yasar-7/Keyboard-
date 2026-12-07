package com.example.ime.model

enum class KeyType {
  CHAR,
  SHIFT,
  BACKSPACE,
  SPACE,
  ENTER,
  MODE_SYMBOLS,
  MODE_SYMBOLS_ALT,
  MODE_ALPHA,
  LANGUAGE_SWITCH,
}

enum class KeyboardPage {
  ALPHA,
  SYMBOLS_1,
  SYMBOLS_2,
  TAMIL_1,
  TAMIL_2,
}

enum class ShiftState {
  OFF,
  SINGLE,
  CAPS_LOCK,
}

data class KeySpec(
  val label: String,
  val output: String = label,
  val type: KeyType = KeyType.CHAR,
  val weight: Float = 1.0f,
  val secondaryHint: String? = null,
  val longPressAlternates: List<String> = emptyList(),
)

object KeyboardLayouts {
  private val numberRow =
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map {
      KeySpec(label = it, output = it, type = KeyType.CHAR, weight = 1f)
    }

  private val qwertyRow1 =
    listOf(
      KeySpec("q", secondaryHint = "1", longPressAlternates = listOf("1")),
      KeySpec("w", secondaryHint = "2", longPressAlternates = listOf("2")),
      KeySpec("e", secondaryHint = "3", longPressAlternates = listOf("3", "é", "è")),
      KeySpec("r", secondaryHint = "4", longPressAlternates = listOf("4")),
      KeySpec("t", secondaryHint = "5", longPressAlternates = listOf("5")),
      KeySpec("y", secondaryHint = "6", longPressAlternates = listOf("6")),
      KeySpec("u", secondaryHint = "7", longPressAlternates = listOf("7", "ü")),
      KeySpec("i", secondaryHint = "8", longPressAlternates = listOf("8", "í")),
      KeySpec("o", secondaryHint = "9", longPressAlternates = listOf("9", "ó")),
      KeySpec("p", secondaryHint = "0", longPressAlternates = listOf("0")),
    )

  private val qwertyRow2 =
    listOf(
      KeySpec("a", secondaryHint = "@", longPressAlternates = listOf("@", "á", "à")),
      KeySpec("s", secondaryHint = "#", longPressAlternates = listOf("#", "$")),
      KeySpec("d", secondaryHint = "₹", longPressAlternates = listOf("₹", "&")),
      KeySpec("f", secondaryHint = "_", longPressAlternates = listOf("_", "-")),
      KeySpec("g", secondaryHint = "-", longPressAlternates = listOf("-", "+")),
      KeySpec("h", secondaryHint = "+", longPressAlternates = listOf("+", "=")),
      KeySpec("j", secondaryHint = "(", longPressAlternates = listOf("(", "[")),
      KeySpec("k", secondaryHint = ")", longPressAlternates = listOf(")", "]")),
      KeySpec("l", secondaryHint = "/", longPressAlternates = listOf("/", "\\")),
    )

  private val qwertyRow3 =
    listOf(
      KeySpec("⇧", "", KeyType.SHIFT, weight = 1.45f),
      KeySpec("z", secondaryHint = "*", longPressAlternates = listOf("*")),
      KeySpec("x", secondaryHint = "\"", longPressAlternates = listOf("\"")),
      KeySpec("c", secondaryHint = "'", longPressAlternates = listOf("'", "ç")),
      KeySpec("v", secondaryHint = ":", longPressAlternates = listOf(":")),
      KeySpec("b", secondaryHint = ";", longPressAlternates = listOf(";")),
      KeySpec("n", secondaryHint = "!", longPressAlternates = listOf("!", "ñ")),
      KeySpec("m", secondaryHint = "?", longPressAlternates = listOf("?")),
      KeySpec("⌫", "", KeyType.BACKSPACE, weight = 1.45f),
    )

  private fun bottomRow(
    leftType: KeyType,
    leftLabel: String,
    languageLabel: String,
    customSymbols: String,
  ): List<KeySpec> {
    val dotAlternates =
      customSymbols.take(12).map { it.toString() }.ifEmpty {
        listOf(",", "!", "?", "@", "#", "-", "/", ":")
      }
    return listOf(
      KeySpec(leftLabel, "", leftType, weight = 1.4f),
      KeySpec(",", ",", KeyType.CHAR, weight = 0.95f, longPressAlternates = listOf(";", ":", "'", "\"")),
      KeySpec("🌐", languageLabel, KeyType.LANGUAGE_SWITCH, weight = 0.95f),
      KeySpec("SPACE", " ", KeyType.SPACE, weight = 3.8f),
      KeySpec(".", ".", KeyType.CHAR, weight = 0.95f, secondaryHint = "…", longPressAlternates = dotAlternates),
      KeySpec("↵", "\n", KeyType.ENTER, weight = 1.55f),
    )
  }

  private val symbols1Row1 =
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) }

  private val symbols1Row2 =
    listOf(
      KeySpec("@"),
      KeySpec("#"),
      KeySpec("₹", longPressAlternates = listOf("$", "€", "£", "¥")),
      KeySpec("_"),
      KeySpec("&"),
      KeySpec("-"),
      KeySpec("+"),
      KeySpec("("),
      KeySpec(")"),
      KeySpec("/"),
    )

  private val symbols1Row3 =
    listOf(
      KeySpec("=\\<", "", KeyType.MODE_SYMBOLS_ALT, weight = 1.45f),
      KeySpec("*"),
      KeySpec("\""),
      KeySpec("'"),
      KeySpec(":"),
      KeySpec(";"),
      KeySpec("!"),
      KeySpec("?"),
      KeySpec("⌫", "", KeyType.BACKSPACE, weight = 1.45f),
    )

  private val symbols2Row1 =
    listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆").map { KeySpec(it) }

  private val symbols2Row2 =
    listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { KeySpec(it) }

  private val symbols2Row3 =
    listOf(
      KeySpec("?123", "", KeyType.MODE_SYMBOLS, weight = 1.45f),
      KeySpec("%"),
      KeySpec("©"),
      KeySpec("®"),
      KeySpec("™"),
      KeySpec("✓"),
      KeySpec("["),
      KeySpec("]"),
      KeySpec("⌫", "", KeyType.BACKSPACE, weight = 1.45f),
    )

  private val tamil1Row1 =
    listOf("ா", "ி", "ீ", "ு", "ூ", "ெ", "ே", "ை", "ொ", "ோ").map { KeySpec(it) }

  private val tamil1Row2 =
    listOf("்", "க", "ச", "ட", "த", "ப", "ற", "ஞ", "ண", "ந").map { KeySpec(it) }

  private val tamil1Row3 =
    listOf(
      KeySpec("அஆ", "", KeyType.MODE_SYMBOLS_ALT, weight = 1.45f),
      KeySpec("ம", longPressAlternates = listOf("ங")),
      KeySpec("ய"),
      KeySpec("ர"),
      KeySpec("ல"),
      KeySpec("வ"),
      KeySpec("ழ"),
      KeySpec("ள"),
      KeySpec("⌫", "", KeyType.BACKSPACE, weight = 1.45f),
    )

  private val tamil2Row1 =
    listOf("அ", "ஆ", "இ", "ஈ", "உ", "ஊ", "எ", "ஏ", "ஐ", "ஒ").map { KeySpec(it) }

  private val tamil2Row2 =
    listOf("ஓ", "ஔ", "ஃ", "ன", "ங", "ஜ", "ஷ", "ஸ", "ஹ", "க்ஷ").map { KeySpec(it) }

  private val tamil2Row3 =
    listOf(
      KeySpec("கசட", "", KeyType.MODE_SYMBOLS, weight = 1.45f),
      KeySpec("ௌ"),
      KeySpec("ௐ"),
      KeySpec("!"),
      KeySpec("?"),
      KeySpec("-"),
      KeySpec("("),
      KeySpec(")"),
      KeySpec("⌫", "", KeyType.BACKSPACE, weight = 1.45f),
    )

  fun buildRows(
    page: KeyboardPage,
    includeNumberRow: Boolean,
    languageLabel: String,
    customSymbols: String,
  ): List<List<KeySpec>> {
    return when (page) {
      KeyboardPage.ALPHA -> {
        val rows = mutableListOf<List<KeySpec>>()
        if (includeNumberRow) rows.add(numberRow)
        rows.add(qwertyRow1)
        rows.add(qwertyRow2)
        rows.add(qwertyRow3)
        rows.add(bottomRow(KeyType.MODE_SYMBOLS, "?123", languageLabel, customSymbols))
        rows
      }
      KeyboardPage.SYMBOLS_1 ->
        listOf(
          symbols1Row1,
          symbols1Row2,
          symbols1Row3,
          bottomRow(KeyType.MODE_ALPHA, "ABC", languageLabel, customSymbols),
        )
      KeyboardPage.SYMBOLS_2 ->
        listOf(
          symbols2Row1,
          symbols2Row2,
          symbols2Row3,
          bottomRow(KeyType.MODE_ALPHA, "ABC", languageLabel, customSymbols),
        )
      KeyboardPage.TAMIL_1 -> {
        val rows = mutableListOf<List<KeySpec>>()
        if (includeNumberRow) rows.add(numberRow)
        rows.add(tamil1Row1)
        rows.add(tamil1Row2)
        rows.add(tamil1Row3)
        rows.add(bottomRow(KeyType.MODE_SYMBOLS, "?123", languageLabel, customSymbols))
        rows
      }
      KeyboardPage.TAMIL_2 -> {
        val rows = mutableListOf<List<KeySpec>>()
        if (includeNumberRow) rows.add(numberRow)
        rows.add(tamil2Row1)
        rows.add(tamil2Row2)
        rows.add(tamil2Row3)
        rows.add(bottomRow(KeyType.MODE_ALPHA, "கசட", languageLabel, customSymbols))
        rows
      }
    }
  }
}
