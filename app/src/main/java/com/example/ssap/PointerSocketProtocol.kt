package com.example.ssap

/**
 * LG webOS Secondary Pointer Input Socket protocol formatter.
 * Commands are sent as UTF-8 text frames terminated with a blank line ("\n\n").
 */
enum class PointerButton(val wireName: String) {
    UP("UP"),
    DOWN("DOWN"),
    LEFT("LEFT"),
    RIGHT("RIGHT"),
    ENTER("ENTER"),
    BACK("BACK"),
    HOME("HOME"),
    MENU("MENU"),
    EXIT("EXIT"),
    INFO("INFO"),
    LIST("LIST"),
    DASH("DASH"),
    RED("RED"),
    GREEN("GREEN"),
    YELLOW("YELLOW"),
    BLUE("BLUE"),
    NUM_0("0"),
    NUM_1("1"),
    NUM_2("2"),
    NUM_3("3"),
    NUM_4("4"),
    NUM_5("5"),
    NUM_6("6"),
    NUM_7("7"),
    NUM_8("8"),
    NUM_9("9"),
    VOLUMEUP("VOLUMEUP"),
    VOLUMEDOWN("VOLUMEDOWN"),
    MUTE("MUTE"),
    CHANNELUP("CHANNELUP"),
    CHANNELDOWN("CHANNELDOWN"),
    PLAY("PLAY"),
    PAUSE("PAUSE"),
    STOP("STOP"),
    REWIND("REWIND"),
    FASTFORWARD("FASTFORWARD")
}

object PointerSocketProtocol {

    fun formatButton(button: PointerButton): String {
        return "type:button\nname:${button.wireName}\n\n"
    }

    fun formatButtonName(name: String): String {
        return "type:button\nname:${name.trim()}\n\n"
    }

    fun formatMove(dx: Int, dy: Int, down: Int = 0): String {
        return "type:move\ndx:$dx\ndy:$dy\ndown:$down\n\n"
    }

    fun formatClick(): String {
        return "type:click\n\n"
    }

    fun formatScroll(dx: Int = 0, dy: Int): String {
        return "type:scroll\ndx:$dx\ndy:$dy\n\n"
    }
}
