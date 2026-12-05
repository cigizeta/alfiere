package io.github.cigizeta.alfiere.desktop.toast

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment

// WinRT toasts through combase.dll. Interface IDs and vtable slots come from the Windows SDK
// headers (windows.ui.notifications.h, windows.data.xml.dom.h). Slots 0-5 of every WinRT
// interface belong to IUnknown and IInspectable, so an interface's own methods start at 6.

private const val IID_TOAST_MANAGER_STATICS = "50AC103F-D235-4598-BBEF-98FE4D1A3AD4"
private const val IID_TOAST_FACTORY = "04124B20-82C6-4229-B109-FD9ED4662B53"
private const val IID_XML_DOCUMENT = "F7F3A506-1E87-42D6-BCFB-B8C809FA5494"
private const val IID_XML_DOCUMENT_IO = "6CD0E74E-EE65-4489-9EBF-CA43E87BA637"
private const val IID_TOAST_NOTIFICATION_2 = "9DFB9FD1-143A-490E-90BF-B9FBA7132DE7"

private const val SLOT_QUERY_INTERFACE = 0
private const val SLOT_CREATE_TOAST_NOTIFIER_WITH_ID = 7 // IToastNotificationManagerStatics
private const val SLOT_CREATE_TOAST_NOTIFICATION = 6 // IToastNotificationFactory
private const val SLOT_PUT_TAG = 6 // IToastNotification2
private const val SLOT_PUT_GROUP = 8 // IToastNotification2
private const val SLOT_LOAD_XML = 6 // IXmlDocumentIO
private const val SLOT_SHOW = 6 // IToastNotifier

private const val RO_INIT_MULTITHREADED = 1
private const val RPC_E_CHANGED_MODE = 0x80010106.toInt()

private val combase = library("combase")
private val roInitialize = combase.function("RoInitialize", INT, INT)
private val windowsCreateString = combase.function("WindowsCreateString", INT, PTR, INT, PTR)
private val windowsDeleteString = combase.function("WindowsDeleteString", INT, PTR)
private val roGetActivationFactory = combase.function("RoGetActivationFactory", INT, PTR, PTR, PTR)
private val roActivateInstance = combase.function("RoActivateInstance", INT, PTR, PTR)

/**
 * Shows one toast under alfiere's identity. Clicking it opens [launch] by protocol activation:
 * Windows handles it on its own, so it works after alfiere has exited; `alfiere:events` starts
 * alfiere on its Radar screen. A "Close" button dismisses it. Each toast replaces the previous one.
 */
fun showToast(title: String, lines: List<String>, launch: String) {
    // scenario="reminder" keeps the toast on screen until the user acts on it, so an alert that
    // arrives while they are away is still there when they return. Windows honours it only for
    // toasts with at least one button. The lines go in one text element, one per line.
    val xml = """<toast scenario="reminder" activationType="protocol" launch="${escape(launch)}">""" +
        """<visual><binding template="ToastGeneric">""" +
        """<text>${escape(title)}</text><text>${escape(lines.joinToString("\n"))}</text>""" +
        """</binding></visual>""" +
        """<actions><action content="Close" activationType="system" arguments="dismiss"/></actions>""" +
        """</toast>"""

    val init = roInitialize.invokeWithArguments(RO_INIT_MULTITHREADED) as Int
    if (init != RPC_E_CHANGED_MODE) check("RoInitialize", init)

    Arena.ofConfined().use { arena ->
        val objects = mutableListOf<MemorySegment>()
        val strings = mutableListOf<MemorySegment>()
        fun hstring(text: String): MemorySegment {
            val out = arena.allocate(PTR)
            check(
                "WindowsCreateString",
                windowsCreateString.invokeWithArguments(arena.wide(text), text.length, out) as Int,
            )
            return out.pointer().also { strings += it }
        }
        fun out(): MemorySegment = arena.allocate(PTR)
        fun MemorySegment.kept(): MemorySegment = pointer().also { objects += it }

        try {
            // The XML document: activate the class, then load the toast's markup.
            val inspectable = out()
            check(
                "RoActivateInstance(XmlDocument)",
                roActivateInstance.invokeWithArguments(hstring("Windows.Data.Xml.Dom.XmlDocument"), inspectable) as Int,
            )
            val docObject = inspectable.kept()
            val docIo = out()
            comCall(docObject, SLOT_QUERY_INTERFACE, "QueryInterface(IXmlDocumentIO)", PTR to arena.guid(IID_XML_DOCUMENT_IO), PTR to docIo)
            val io = docIo.kept()
            comCall(io, SLOT_LOAD_XML, "LoadXml", PTR to hstring(xml))
            val docOut = out()
            comCall(docObject, SLOT_QUERY_INTERFACE, "QueryInterface(IXmlDocument)", PTR to arena.guid(IID_XML_DOCUMENT), PTR to docOut)
            val document = docOut.kept()

            // The notification, from the document.
            val factoryOut = out()
            check(
                "RoGetActivationFactory(ToastNotification)",
                roGetActivationFactory.invokeWithArguments(
                    hstring("Windows.UI.Notifications.ToastNotification"), arena.guid(IID_TOAST_FACTORY), factoryOut,
                ) as Int,
            )
            val factory = factoryOut.kept()
            val toastOut = out()
            comCall(factory, SLOT_CREATE_TOAST_NOTIFICATION, "CreateToastNotification", PTR to document, PTR to toastOut)
            val toast = toastOut.kept()

            // One fixed tag and group: a toast describes the state at one check, so Windows
            // replaces the previous one instead of stacking stale ones in the Notification Center.
            val toast2Out = out()
            comCall(toast, SLOT_QUERY_INTERFACE, "QueryInterface(IToastNotification2)", PTR to arena.guid(IID_TOAST_NOTIFICATION_2), PTR to toast2Out)
            val toast2 = toast2Out.kept()
            comCall(toast2, SLOT_PUT_TAG, "put_Tag", PTR to hstring("state"))
            comCall(toast2, SLOT_PUT_GROUP, "put_Group", PTR to hstring("radar"))

            // The notifier for alfiere's identity, which shows it.
            val managerOut = out()
            check(
                "RoGetActivationFactory(ToastNotificationManager)",
                roGetActivationFactory.invokeWithArguments(
                    hstring("Windows.UI.Notifications.ToastNotificationManager"), arena.guid(IID_TOAST_MANAGER_STATICS), managerOut,
                ) as Int,
            )
            val manager = managerOut.kept()
            val notifierOut = out()
            comCall(manager, SLOT_CREATE_TOAST_NOTIFIER_WITH_ID, "CreateToastNotifierWithId", PTR to hstring(APP_ID), PTR to notifierOut)
            val notifier = notifierOut.kept()
            comCall(notifier, SLOT_SHOW, "Show", PTR to toast)
        } finally {
            objects.asReversed().forEach(::release)
            strings.forEach { windowsDeleteString.invokeWithArguments(it) }
        }
    }
}

private fun escape(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
