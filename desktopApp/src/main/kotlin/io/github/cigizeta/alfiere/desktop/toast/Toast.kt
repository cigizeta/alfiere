package io.github.cigizeta.alfiere.desktop.toast

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment

// WinRT toasts through combase.dll. Interface IDs and vtable slots come from the Windows SDK
// headers (windows.ui.notifications.h, windows.data.xml.dom.h, windows.foundation.collections.h).
// Slots 0-5 of every WinRT interface belong to IUnknown and IInspectable, so an interface's own
// methods start at 6.

private const val IID_TOAST_MANAGER_STATICS = "50AC103F-D235-4598-BBEF-98FE4D1A3AD4"
private const val IID_TOAST_MANAGER_STATICS_2 = "7AB93C52-0E48-4750-BA9D-1A4113981847"
private const val IID_TOAST_HISTORY = "5CADDC63-01D3-4C97-986F-0533483FEE14"
private const val IID_TOAST_HISTORY_2 = "3BC3D253-2F31-4092-9129-8AD5ABF067DA"
private const val IID_TOAST_FACTORY = "04124B20-82C6-4229-B109-FD9ED4662B53"
private const val IID_XML_DOCUMENT = "F7F3A506-1E87-42D6-BCFB-B8C809FA5494"
private const val IID_XML_DOCUMENT_IO = "6CD0E74E-EE65-4489-9EBF-CA43E87BA637"
private const val IID_TOAST_NOTIFICATION_2 = "9DFB9FD1-143A-490E-90BF-B9FBA7132DE7"

private const val SLOT_QUERY_INTERFACE = 0
private const val SLOT_CREATE_TOAST_NOTIFIER_WITH_ID = 7 // IToastNotificationManagerStatics
private const val SLOT_GET_HISTORY = 6 // IToastNotificationManagerStatics2
private const val SLOT_REMOVE_GROUPED_TAG_WITH_ID = 8 // IToastNotificationHistory
private const val SLOT_GET_HISTORY_WITH_ID = 7 // IToastNotificationHistory2
private const val SLOT_VECTOR_SIZE = 7 // IVectorView
private const val SLOT_CREATE_TOAST_NOTIFICATION = 6 // IToastNotificationFactory
private const val SLOT_PUT_TAG = 6 // IToastNotification2
private const val SLOT_PUT_GROUP = 8 // IToastNotification2
private const val SLOT_PUT_SUPPRESS_POPUP = 10 // IToastNotification2
private const val SLOT_LOAD_XML = 6 // IXmlDocumentIO
private const val SLOT_SHOW = 6 // IToastNotifier

// One fixed tag and group: a toast lists the games playing at one check, so each replaces the
// previous one instead of stacking stale ones in the Notification Center.
private const val TAG = "state"
private const val GROUP = "radar"

private const val RO_INIT_MULTITHREADED = 1
private const val RPC_E_CHANGED_MODE = 0x80010106.toInt()

private val combase = library("combase")
private val roInitialize = combase.function("RoInitialize", INT, INT)
private val windowsCreateString = combase.function("WindowsCreateString", INT, PTR, INT, PTR)
private val windowsDeleteString = combase.function("WindowsDeleteString", INT, PTR)
private val roGetActivationFactory = combase.function("RoGetActivationFactory", INT, PTR, PTR, PTR)
private val roActivateInstance = combase.function("RoActivateInstance", INT, PTR, PTR)

/**
 * Shows the toast under alfiere's identity, replacing the previous one. With [popup] false it goes
 * straight to the Notification Center, without popping up or a sound: a silent update. Clicking
 * it opens [launch] by protocol activation: Windows handles it on its own, so it works after
 * alfiere has exited; `alfiere:events` starts alfiere on its Radar screen. A "Close" button
 * dismisses it.
 */
fun showToast(title: String, lines: List<String>, launch: String, popup: Boolean = true, footnote: String? = null) {
    // scenario="reminder" keeps the toast on screen until the user acts on it, so an alert that
    // arrives while they are away is still there when they return. Windows honours it only for
    // toasts with at least one button. The lines go in one text element, one per line; Windows
    // shows at most four lines of it, so a [footnote] goes in the attribution line, small, under
    // the body, outside that limit.
    //
    // The title is in Windows' own title style, not bold (the developer, 2026-12-05). Tried and
    // dropped: an adaptive group with hint-style="base" is bold, but a toast without a plain
    // text element gets Windows' own "New notification" on top, and a zero-width one leaves an
    // empty line there (as an attribution line it does not count).
    val xml = """<toast scenario="reminder" activationType="protocol" launch="${escape(launch)}">""" +
        """<visual><binding template="ToastGeneric">""" +
        """<text>${escape(title)}</text><text>${escape(lines.joinToString("\n"))}</text>""" +
        (footnote?.let { """<text placement="attribution">${escape(it)}</text>""" } ?: "") +
        """</binding></visual>""" +
        """<actions><action content="Close" activationType="system" arguments="dismiss"/></actions>""" +
        """</toast>"""

    winrt {
        // The XML document: activate the class, then load the toast's markup.
        val inspectable = out()
        check(
            "RoActivateInstance(XmlDocument)",
            roActivateInstance.invokeWithArguments(hstring("Windows.Data.Xml.Dom.XmlDocument"), inspectable) as Int,
        )
        val docObject = inspectable.kept()
        val io = query(docObject, IID_XML_DOCUMENT_IO, "IXmlDocumentIO")
        comCall(io, SLOT_LOAD_XML, "LoadXml", PTR to hstring(xml))
        val document = query(docObject, IID_XML_DOCUMENT, "IXmlDocument")

        // The notification, from the document.
        val factory = factory("Windows.UI.Notifications.ToastNotification", IID_TOAST_FACTORY)
        val toastOut = out()
        comCall(factory, SLOT_CREATE_TOAST_NOTIFICATION, "CreateToastNotification", PTR to document, PTR to toastOut)
        val toast = toastOut.kept()

        val toast2 = query(toast, IID_TOAST_NOTIFICATION_2, "IToastNotification2")
        comCall(toast2, SLOT_PUT_TAG, "put_Tag", PTR to hstring(TAG))
        comCall(toast2, SLOT_PUT_GROUP, "put_Group", PTR to hstring(GROUP))
        if (!popup) comCall(toast2, SLOT_PUT_SUPPRESS_POPUP, "put_SuppressPopup", BYTE to 1.toByte())

        // The notifier for alfiere's identity, which shows it.
        val manager = factory("Windows.UI.Notifications.ToastNotificationManager", IID_TOAST_MANAGER_STATICS)
        val notifierOut = out()
        comCall(manager, SLOT_CREATE_TOAST_NOTIFIER_WITH_ID, "CreateToastNotifierWithId", PTR to hstring(APP_ID), PTR to notifierOut)
        comCall(notifierOut.kept(), SLOT_SHOW, "Show", PTR to toast)
    }
}

/** Whether alfiere's toast is still in the Notification Center: not dismissed, not clicked. */
fun toastShowing(): Boolean = winrt {
    val history2 = query(history(), IID_TOAST_HISTORY_2, "IToastNotificationHistory2")
    val listOut = out()
    comCall(history2, SLOT_GET_HISTORY_WITH_ID, "GetHistoryWithId", PTR to hstring(APP_ID), PTR to listOut)
    val size = arena.allocate(INT)
    comCall(listOut.kept(), SLOT_VECTOR_SIZE, "IVectorView.get_Size", PTR to size)
    size.get(INT, 0) > 0
}

/** Removes alfiere's toast from the Notification Center, if there. */
fun removeToast() {
    winrt {
        comCall(
            history(),
            SLOT_REMOVE_GROUPED_TAG_WITH_ID,
            "RemoveGroupedTagWithId",
            PTR to hstring(TAG),
            PTR to hstring(GROUP),
            PTR to hstring(APP_ID),
        )
    }
}

/** The objects and strings of one WinRT conversation, all released at its end. */
private class WinRt(val arena: Arena) {
    val objects = mutableListOf<MemorySegment>()
    val strings = mutableListOf<MemorySegment>()

    fun hstring(text: String): MemorySegment {
        val out = arena.allocate(PTR)
        check("WindowsCreateString", windowsCreateString.invokeWithArguments(arena.wide(text), text.length, out) as Int)
        return out.pointer().also { strings += it }
    }

    fun out(): MemorySegment = arena.allocate(PTR)

    fun MemorySegment.kept(): MemorySegment = pointer().also { objects += it }

    fun query(self: MemorySegment, iid: String, name: String): MemorySegment {
        val out = out()
        comCall(self, SLOT_QUERY_INTERFACE, "QueryInterface($name)", PTR to arena.guid(iid), PTR to out)
        return out.kept()
    }

    fun factory(className: String, iid: String): MemorySegment {
        val out = out()
        check(
            "RoGetActivationFactory($className)",
            roGetActivationFactory.invokeWithArguments(hstring(className), arena.guid(iid), out) as Int,
        )
        return out.kept()
    }

    /** ToastNotificationManager.History. */
    fun history(): MemorySegment {
        val manager = factory("Windows.UI.Notifications.ToastNotificationManager", IID_TOAST_MANAGER_STATICS_2)
        val out = out()
        comCall(manager, SLOT_GET_HISTORY, "get_History", PTR to out)
        return query(out.kept(), IID_TOAST_HISTORY, "IToastNotificationHistory")
    }
}

private fun <T> winrt(block: WinRt.() -> T): T {
    val init = roInitialize.invokeWithArguments(RO_INIT_MULTITHREADED) as Int
    if (init != RPC_E_CHANGED_MODE) check("RoInitialize", init)
    return Arena.ofConfined().use { arena ->
        val session = WinRt(arena)
        try {
            session.block()
        } finally {
            session.objects.asReversed().forEach(::release)
            session.strings.forEach { windowsDeleteString.invokeWithArguments(it) }
        }
    }
}

private fun escape(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
