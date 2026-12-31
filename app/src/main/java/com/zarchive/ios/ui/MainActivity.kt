package com.zarchive.ios.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.webkit.MimeTypeMap
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.zarchive.ios.R
import com.zarchive.ios.archive.ArchiveEngine
import com.zarchive.ios.databinding.ActivityMainBinding
import com.zarchive.ios.editor.TextEditorActivity
import com.zarchive.ios.glass.LiquidAnimationHelper
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper
import com.zarchive.ios.installer.InstallApkActivity
import com.zarchive.ios.io.FileClipboard
import com.zarchive.ios.io.PrivilegedStorage
import com.zarchive.ios.model.FileItem
import com.zarchive.ios.service.FileOpsService
import com.zarchive.ios.util.FormatUtils
import com.zarchive.ios.viewer.ImageViewerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: FileAdapter
    private lateinit var glassConfig: LiquidGlassConfig
    private var shimmerAnimator: ValueAnimator? = null

    private var activeTab = 0
    private val tabPaths = arrayOf(
        Environment.getExternalStorageDirectory(),
        Environment.getExternalStorageDirectory()
    )
    private var currentDir: File
        get() = tabPaths[activeTab]
        set(value) { tabPaths[activeTab] = value }

    private var browsingArchive: File? = null
    private var archivePassword: String? = null
    private var multiSelectMode = false
    private val selectedPaths = linkedSetOf<String>()
    private var fabExpanded = false
    private var allLoadedItems: List<FileItem> = emptyList()
    private var searchQuery: String = ""

    private val opsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val err = intent?.getStringExtra(FileOpsService.EXTRA_ERROR)
            if (err != null) {
                Toast.makeText(this@MainActivity, "Error: $err", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this@MainActivity, "Operation completed", Toast.LENGTH_SHORT).show()
            }
            loadCurrentDirectory()
            updateContextBar()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val home = File(prefs.getString("homePath", Environment.getExternalStorageDirectory().absolutePath) ?: "")
        if (home.exists() && home.isDirectory) {
            tabPaths[0] = home
            tabPaths[1] = home
        }

        adapter = FileAdapter(
            onClick = { handleItemClick(it) },
            onLongClick = { handleItemLongClick(it) },
            onIconClick = { toggleSelection(it) }
        )
        binding.rvFiles.adapter = adapter

        LiquidGlassHelper.applySystemBarInsets(
            activity = this,
            topTarget = binding.contentColumn,
            bottomTarget = binding.rvFiles,
            extraBottomViews = listOf(binding.fabAdd, binding.fabMenu)
        )
        setupClicks()
        ensureStoragePermission()
        handleIncomingIntent(intent)
        applyLiquidGlass()
        loadCurrentDirectory()
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(FileOpsService.ACTION_OP_DONE)
        ContextCompat.registerReceiver(this, opsReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        applyLiquidGlass()
        loadCurrentDirectory()
        updateContextBar()
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(opsReceiver) }
        shimmerAnimator?.cancel()
    }

    private fun applyLiquidGlass() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        glassConfig = LiquidGlassConfig.load(this)
        adapter.glassConfig = glassConfig
        adapter.viewMode = prefs.getString("viewMode", "detail") ?: "detail"
        adapter.showSize = prefs.getBoolean("showSize", true)
        adapter.showDate = prefs.getBoolean("showDate", true)
        adapter.showThumbnails = prefs.getBoolean("showThumbnails", true)

        val span = if (adapter.viewMode == "grid") 3 else 1
        binding.rvFiles.layoutManager = if (span > 1) GridLayoutManager(this, span) else LinearLayoutManager(this)
        binding.rvFiles.overScrollMode = if (glassConfig.overscrollBounce) View.OVER_SCROLL_ALWAYS else View.OVER_SCROLL_NEVER

        shimmerAnimator?.cancel()
        LiquidGlassHelper.applyCustomBackground(this, binding.rootContainer, binding.ivCustomBg, binding.viewBgDim, glassConfig)
        shimmerAnimator = LiquidGlassHelper.applyLiquidBar(binding.liquidToolbar, glassConfig)
        LiquidGlassHelper.applyCardGlass(binding.contextBar, glassConfig)
        LiquidGlassHelper.applyCardGlass(binding.fabNewFolder, glassConfig)
        LiquidGlassHelper.applyCardGlass(binding.fabNewFile, glassConfig)
        LiquidGlassHelper.applyCardGlass(binding.fabNewArchive, glassConfig)

        val showFab = prefs.getBoolean("showFab", true)
        binding.fabAdd.visibility = if (showFab) View.VISIBLE else View.GONE
        binding.fabAdd.alpha = if (prefs.getBoolean("transparentFab", false)) 0.72f else 1f
        binding.fabAdd.backgroundTintList = android.content.res.ColorStateList.valueOf(glassConfig.accentColor)

        binding.tabStrip.visibility = if (prefs.getBoolean("twoTabs", false)) View.VISIBLE else View.GONE
        updateTabLabels()

        if (glassConfig.barAutoCollapse) {
            binding.rvFiles.clearOnScrollListeners()
            binding.rvFiles.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    val scrolled = rv.computeVerticalScrollOffset() > 16
                    binding.liquidToolbar.animate()
                        .scaleX(if (scrolled && glassConfig.barStyle == "floating_pill") 0.985f else 1f)
                        .translationZ(if (scrolled) 10f else 4f)
                        .setDuration(140L).start()
                }
            })
        }

        listOf(binding.btnSearch, binding.btnViewMode, binding.btnMultiSelect, binding.btnMore, binding.fabAdd).forEach {
            LiquidAnimationHelper.attachClickAnimation(it, glassConfig)
        }
        adapter.notifyDataSetChanged()
    }

    private fun setupClicks() {
        binding.navTitleArea.setOnClickListener { showNavigationPopup() }
        binding.btnSearch.setOnClickListener { showSearchDialog() }
        binding.btnViewMode.setOnClickListener { showViewSortPopup(it) }
        binding.btnMultiSelect.setOnClickListener {
            multiSelectMode = !multiSelectMode
            if (!multiSelectMode) selectedPaths.clear()
            adapter.selectedPaths = selectedPaths
            adapter.notifyDataSetChanged()
            updateContextBar()
            Toast.makeText(this, if (multiSelectMode) "Multi-select enabled" else "Multi-select off", Toast.LENGTH_SHORT).show()
        }
        binding.btnMore.setOnClickListener { showOverflowPopup(it) }

        binding.tabOne.setOnClickListener { switchTab(0) }
        binding.tabTwo.setOnClickListener { switchTab(1) }

        binding.fabAdd.setOnClickListener { toggleFabMenu() }
        binding.fabOverlay.setOnClickListener { if (fabExpanded) toggleFabMenu() }
        binding.fabNewFolder.setOnClickListener { toggleFabMenu(); showCreateDialog(isFolder = true) }
        binding.fabNewFile.setOnClickListener { toggleFabMenu(); showCreateDialog(isFolder = false) }
        binding.fabNewArchive.setOnClickListener {
            toggleFabMenu()
            val files = if (selectedPaths.isNotEmpty()) selectedPaths.map { File(it) } else listOfNotNull(currentDir.listFiles()?.firstOrNull())
            showCompressDialog(files)
        }

        binding.btnContextCancel.setOnClickListener {
            if (selectedPaths.isNotEmpty()) {
                selectedPaths.clear()
                multiSelectMode = false
                adapter.selectedPaths = selectedPaths
                adapter.notifyDataSetChanged()
            } else {
                FileClipboard.clear()
            }
            updateContextBar()
        }
        binding.btnContextPrimary.setOnClickListener {
            if (FileClipboard.hasItems && selectedPaths.isEmpty()) {
                val action = if (FileClipboard.mode == FileClipboard.Mode.CUT) FileOpsService.ACTION_MOVE else FileOpsService.ACTION_COPY
                startServiceOp(
                    Intent(this, FileOpsService::class.java)
                        .setAction(action)
                        .putStringArrayListExtra(FileOpsService.EXTRA_PATHS, ArrayList(FileClipboard.items.map { it.absolutePath }))
                        .putExtra(FileOpsService.EXTRA_DEST, currentDir.absolutePath)
                )
                FileClipboard.clear()
                updateContextBar()
            } else {
                showSelectionActionsMenu(it)
            }
        }
        binding.btnContextActions.setOnClickListener { showSelectionActionsMenu(it) }
    }

    private fun switchTab(index: Int) {
        if (activeTab == index) return
        activeTab = index
        browsingArchive = null
        selectedPaths.clear()
        updateTabLabels()
        loadCurrentDirectory()
    }

    private fun updateTabLabels() {
        binding.tabOne.text = tabPaths[0].name.ifEmpty { "Storage" }
        binding.tabTwo.text = tabPaths[1].name.ifEmpty { "Storage" }
        binding.tabOne.alpha = if (activeTab == 0) 1f else 0.55f
        binding.tabTwo.alpha = if (activeTab == 1) 1f else 0.55f
    }

    private fun toggleFabMenu() {
        fabExpanded = !fabExpanded
        binding.fabOverlay.visibility = if (fabExpanded) View.VISIBLE else View.GONE
        binding.fabAdd.animate().rotation(if (fabExpanded) 45f else 0f).setDuration(180L).start()
        LiquidAnimationHelper.animateFabBurst(binding.fabMenu, fabExpanded, glassConfig)
    }

    private fun loadCurrentDirectory() {
        val archive = browsingArchive
        if (archive != null) {
            binding.tvFolderTitle.text = "${archive.name} ▾"
            binding.tvFolderPath.text = archive.absolutePath
            lifecycleScope.launch {
                val items = withContext(Dispatchers.IO) {
                    runCatching { ArchiveEngine.listEntries(archive, archivePassword) }.getOrElse { emptyList() }
                }
                val list = mutableListOf(FileItem("..", archive.parent ?: "/", true, 0, 0, isParent = true))
                list.addAll(items)
                allLoadedItems = list
                applyFilterAndShow()
            }
            return
        }

        val dir = currentDir
        binding.tvFolderTitle.text = "${dir.name.ifEmpty { "Storage" }} ▾"
        binding.tvFolderPath.text = dir.absolutePath

        lifecycleScope.launch {
            val prefs = PreferenceManager.getDefaultSharedPreferences(this@MainActivity)
            val showHidden = prefs.getBoolean("showHidden", false)
            val showUp = prefs.getBoolean("showUpItem", true)
            val sortType = prefs.getString("sortType", "name") ?: "name"
            val sortDesc = prefs.getBoolean("sortDesc", false)

            val items = withContext(Dispatchers.IO) {
                val raw = dir.listFiles()?.toList().orEmpty()
                    .filter { showHidden || !it.name.startsWith(".") }
                    .map {
                        FileItem(
                            name = it.name,
                            path = it.absolutePath,
                            isDirectory = it.isDirectory,
                            size = if (it.isDirectory) 0L else it.length(),
                            lastModified = it.lastModified()
                        )
                    }
                val cmp = when (sortType) {
                    "date" -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.lastModified }
                    "size" -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.size }
                    "type" -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.extension }
                    else -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
                }
                val sorted = raw.sortedWith(if (sortDesc) cmp.reversed() else cmp)
                buildList {
                    if (showUp && dir.parentFile != null) {
                        add(FileItem("..", dir.parentFile!!.absolutePath, true, 0, 0, isParent = true))
                    }
                    addAll(sorted)
                }
            }
            allLoadedItems = items
            applyFilterAndShow()
        }
    }

    private fun applyFilterAndShow() {
        val shown = if (searchQuery.isBlank()) allLoadedItems else {
            allLoadedItems.filter { it.isParent || it.name.contains(searchQuery, ignoreCase = true) }
        }
        adapter.selectedPaths = selectedPaths
        adapter.submit(shown)
        binding.tvEmpty.visibility = if (shown.none { !it.isParent }) View.VISIBLE else View.GONE
    }

    private fun handleItemClick(item: FileItem) {
        if (multiSelectMode && !item.isParent) {
            toggleSelection(item)
            return
        }
        if (item.isParent) {
            if (browsingArchive != null) {
                browsingArchive = null
                archivePassword = null
            } else {
                currentDir.parentFile?.let { currentDir = it }
            }
            searchQuery = ""
            loadCurrentDirectory()
            return
        }
        if (item.isArchiveEntry) {
            browsingArchive?.let { showArchiveEntryActions(it, item) }
            return
        }
        if (item.isDirectory) {
            if (PrivilegedStorage.isRestrictedAndroidDir(item.file) && !item.file.canRead()) {
                Toast.makeText(this, "Grant Shizuku or Root in Settings for Android/data & obb", Toast.LENGTH_LONG).show()
                return
            }
            currentDir = item.file
            searchQuery = ""
            loadCurrentDirectory()
            return
        }
        when {
            item.isArchive -> showArchiveActionDialog(item.file)
            item.isApk || item.isSplitApk -> startActivity(
                Intent(this, InstallApkActivity::class.java).putExtra("path", item.path)
            )
            item.isImage -> startActivity(
                Intent(this, ImageViewerActivity::class.java).putExtra("path", item.path)
            )
            item.isText -> startActivity(
                Intent(this, TextEditorActivity::class.java).putExtra("path", item.path)
            )
            else -> openWithSystem(item.file)
        }
    }

    private fun handleItemLongClick(item: FileItem) {
        if (item.isParent || item.isArchiveEntry) return
        val actions = listOf(
            com.zarchive.ios.glass.LiquidAction("View / Open", R.drawable.ic_open),
            com.zarchive.ios.glass.LiquidAction("Compress…", R.drawable.ic_archive),
            com.zarchive.ios.glass.LiquidAction("Copy", R.drawable.ic_copy),
            com.zarchive.ios.glass.LiquidAction("Cut", R.drawable.ic_cut),
            com.zarchive.ios.glass.LiquidAction("Rename", R.drawable.ic_rename),
            com.zarchive.ios.glass.LiquidAction("Delete", R.drawable.ic_delete, isDestructive = true),
            com.zarchive.ios.glass.LiquidAction("Information", R.drawable.ic_info),
            com.zarchive.ios.glass.LiquidAction("Share", R.drawable.ic_share)
        )
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, item.name, actions) { which ->
            when (which) {
                0 -> handleItemClick(item)
                1 -> showCompressDialog(listOf(item.file))
                2 -> { FileClipboard.set(listOf(item.file), FileClipboard.Mode.COPY); updateContextBar() }
                3 -> { FileClipboard.set(listOf(item.file), FileClipboard.Mode.CUT); updateContextBar() }
                4 -> showRenameDialog(item.file)
                5 -> confirmDelete(listOf(item.file))
                6 -> showInfoDialog(item.file)
                7 -> shareFile(item.file)
            }
        }
    }

    private fun toggleSelection(item: FileItem) {
        if (item.path in selectedPaths) selectedPaths.remove(item.path)
        else selectedPaths.add(item.path)
        multiSelectMode = selectedPaths.isNotEmpty()
        adapter.selectedPaths = selectedPaths
        adapter.notifyDataSetChanged()
        updateContextBar()
    }

    private fun updateContextBar() {
        when {
            selectedPaths.isNotEmpty() -> {
                binding.contextBar.visibility = View.VISIBLE
                binding.tvContextInfo.text = "${selectedPaths.size} selected"
                binding.btnContextPrimary.text = "Actions"
                binding.btnContextActions.visibility = View.GONE
            }
            FileClipboard.hasItems -> {
                binding.contextBar.visibility = View.VISIBLE
                val label = if (FileClipboard.mode == FileClipboard.Mode.CUT) "Move" else "Copy"
                binding.tvContextInfo.text = "$label ${FileClipboard.items.size} item(s)"
                binding.btnContextPrimary.text = "Paste"
                binding.btnContextActions.visibility = View.GONE
            }
            else -> binding.contextBar.visibility = View.GONE
        }
    }

    private fun showSelectionActionsMenu(anchor: View) {
        val actions = listOf(
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_copy), R.drawable.ic_copy),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_cut), R.drawable.ic_cut),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_compress), R.drawable.ic_archive),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_extract_to), R.drawable.ic_open),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_delete), R.drawable.ic_delete, isDestructive = true),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_select_all), R.drawable.ic_check_box),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_invert_select), R.drawable.ic_tune),
            com.zarchive.ios.glass.LiquidAction(getString(R.string.menu_clear_select), R.drawable.ic_back)
        )
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, "${selectedPaths.size} selected", actions) { which ->
            val files = selectedPaths.map { File(it) }
            when (which) {
                0 -> { FileClipboard.set(files, FileClipboard.Mode.COPY); selectedPaths.clear(); multiSelectMode = false }
                1 -> { FileClipboard.set(files, FileClipboard.Mode.CUT); selectedPaths.clear(); multiSelectMode = false }
                2 -> showCompressDialog(files)
                3 -> files.firstOrNull { FileItem(it.name, it.path, it.isDirectory, 0, 0).isArchive }?.let { startExtract(it, currentDir, null) }
                4 -> confirmDelete(files)
                5 -> allLoadedItems.filter { !it.isParent }.forEach { selectedPaths.add(it.path) }
                6 -> {
                    val all = allLoadedItems.filter { !it.isParent }.map { it.path }.toSet()
                    val next = all - selectedPaths
                    selectedPaths.clear(); selectedPaths.addAll(next)
                }
                7 -> { selectedPaths.clear(); multiSelectMode = false }
            }
            adapter.selectedPaths = selectedPaths
            adapter.notifyDataSetChanged()
            updateContextBar()
        }
    }

    private fun showArchiveActionDialog(arc: File) {
        val options = listOf(
            com.zarchive.ios.glass.LiquidAction("View contents", R.drawable.ic_open),
            com.zarchive.ios.glass.LiquidAction("Extract here", R.drawable.ic_archive),
            com.zarchive.ios.glass.LiquidAction("Extract to ./${arc.nameWithoutExtension}/", R.drawable.ic_folder),
            com.zarchive.ios.glass.LiquidAction("Test archive", R.drawable.ic_check_box),
            com.zarchive.ios.glass.LiquidAction("Information", R.drawable.ic_info)
        )
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, arc.name, options) { which ->
            when (which) {
                0 -> { browsingArchive = arc; loadCurrentDirectory() }
                1 -> startExtract(arc, currentDir, null)
                2 -> startExtract(arc, File(currentDir, arc.nameWithoutExtension), null)
                3 -> lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) { ArchiveEngine.testArchive(arc) }
                    Toast.makeText(this@MainActivity, if (ok) "Archive contains no errors" else "Corrupt or password-protected", Toast.LENGTH_LONG).show()
                }
                4 -> showInfoDialog(arc)
            }
        }
    }

    private fun showArchiveEntryActions(arc: File, entry: FileItem) {
        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = entry.name,
            message = "Extract ${arc.name} to current folder?",
            positiveText = "Extract all",
            negativeText = "Cancel",
            onPositive = { startExtract(arc, currentDir, archivePassword) }
        )
    }

    private fun showCompressDialog(files: List<File>) {
        if (files.isEmpty()) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 8)
        }
        val etName = EditText(this).apply {
            hint = "Archive name"
            setText(files.first().nameWithoutExtension)
        }
        val spFormat = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, arrayOf("zip", "7z", "tar", "tar.gz", "tar.bz2", "tar.xz", "tar.zst"))
        }
        val etPwd = EditText(this).apply { hint = "Password (optional, ZIP AES)" }
        box.addView(etName); box.addView(spFormat); box.addView(etPwd)

        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = "Create archive",
            bodyView = box,
            positiveText = "OK",
            negativeText = "Cancel",
            onPositive = {
                val fmt = spFormat.selectedItem.toString()
                val name = etName.text.toString().ifBlank { "archive" }
                val dest = File(currentDir, "$name.$fmt")
                val pwd = etPwd.text.toString().takeIf { it.isNotBlank() }
                startServiceOp(
                    Intent(this, FileOpsService::class.java)
                        .setAction(FileOpsService.ACTION_COMPRESS)
                        .putStringArrayListExtra(FileOpsService.EXTRA_PATHS, ArrayList(files.map { it.absolutePath }))
                        .putExtra(FileOpsService.EXTRA_DEST, dest.absolutePath)
                        .putExtra(FileOpsService.EXTRA_FORMAT, fmt)
                        .putExtra(FileOpsService.EXTRA_LEVEL, 5)
                        .putExtra(FileOpsService.EXTRA_PASSWORD, pwd)
                )
            }
        )
    }

    private fun startExtract(archive: File, destDir: File, password: String?) {
        startServiceOp(
            Intent(this, FileOpsService::class.java)
                .setAction(FileOpsService.ACTION_EXTRACT)
                .putExtra(FileOpsService.EXTRA_SOURCE, archive.absolutePath)
                .putExtra(FileOpsService.EXTRA_DEST, destDir.absolutePath)
                .putExtra(FileOpsService.EXTRA_PASSWORD, password)
        )
    }

    private fun startServiceOp(intent: Intent) {
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "Started in background…", Toast.LENGTH_SHORT).show()
    }

    private fun showCreateDialog(isFolder: Boolean) {
        val et = EditText(this).apply { hint = if (isFolder) "New folder name" else "New file name" }
        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = if (isFolder) "New folder" else "New file",
            bodyView = et,
            positiveText = "Create",
            negativeText = "Cancel",
            onPositive = {
                val name = et.text.toString().trim()
                if (name.isNotEmpty()) {
                    val f = File(currentDir, name)
                    val ok = if (isFolder) f.mkdirs() else f.createNewFile()
                    if (!ok) Toast.makeText(this, "Failed to create $name", Toast.LENGTH_SHORT).show()
                    loadCurrentDirectory()
                }
            }
        )
    }

    private fun showRenameDialog(file: File) {
        val et = EditText(this).apply { setText(file.name) }
        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = "Rename",
            bodyView = et,
            positiveText = "OK",
            negativeText = "Cancel",
            onPositive = {
                val newName = et.text.toString().trim()
                if (newName.isNotEmpty()) {
                    file.renameTo(File(file.parentFile, newName))
                    loadCurrentDirectory()
                }
            }
        )
    }

    private fun confirmDelete(files: List<File>) {
        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = "Delete ${files.size} item(s)?",
            message = files.joinToString("\n") { it.name },
            positiveText = "Delete",
            negativeText = "Cancel",
            onPositive = {
                files.forEach { it.deleteRecursively() }
                selectedPaths.clear()
                multiSelectMode = false
                loadCurrentDirectory()
                updateContextBar()
            }
        )
    }

    private fun showInfoDialog(file: File) {
        lifecycleScope.launch {
            val md5 = withContext(Dispatchers.IO) {
                if (file.isFile && file.length() < 150 * 1024 * 1024) {
                    runCatching { FormatUtils.computeDigest(file, "MD5") }.getOrDefault("—")
                } else "—"
            }
            val msg = buildString {
                appendLine("Path: ${file.absolutePath}")
                appendLine("Type: ${if (file.isDirectory) "Folder" else "File"}")
                if (file.isFile) appendLine("Size: ${FormatUtils.formatSize(file.length())}")
                appendLine("Modified: ${FormatUtils.formatDate(file.lastModified())}")
                appendLine("Readable: ${file.canRead()} • Writable: ${file.canWrite()}")
                if (md5 != "—") appendLine("MD5: $md5")
            }
            com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
                context = this@MainActivity,
                title = file.name,
                message = msg.trim(),
                positiveText = "OK"
            )
        }
    }

    private fun showSearchDialog() {
        val et = EditText(this).apply {
            hint = "Filter current folder…"
            setText(searchQuery)
        }
        com.zarchive.ios.glass.LiquidDialogHelper.showCustom(
            context = this,
            title = "Search",
            bodyView = et,
            positiveText = "Filter",
            neutralText = "Clear",
            onPositive = {
                searchQuery = et.text.toString()
                applyFilterAndShow()
            },
            onNeutral = {
                searchQuery = ""
                applyFilterAndShow()
            }
        )
    }

    private fun showViewSortPopup(anchor: View) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val actions = listOf(
            com.zarchive.ios.glass.LiquidAction("View: Detailed", R.drawable.ic_view_mode),
            com.zarchive.ios.glass.LiquidAction("View: Compact", R.drawable.ic_sort),
            com.zarchive.ios.glass.LiquidAction("View: Grid", R.drawable.ic_tabs),
            com.zarchive.ios.glass.LiquidAction("Sort: Name", R.drawable.ic_sort),
            com.zarchive.ios.glass.LiquidAction("Sort: Date", R.drawable.ic_file),
            com.zarchive.ios.glass.LiquidAction("Sort: Size", R.drawable.ic_info),
            com.zarchive.ios.glass.LiquidAction("Sort: Type", R.drawable.ic_archive),
            com.zarchive.ios.glass.LiquidAction("Toggle hidden files", R.drawable.ic_visibility)
        )
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, "View & Sort", actions) { which ->
            val e = prefs.edit()
            when (which) {
                0 -> e.putString("viewMode", "detail")
                1 -> e.putString("viewMode", "compact")
                2 -> e.putString("viewMode", "grid")
                3 -> e.putString("sortType", "name")
                4 -> e.putString("sortType", "date")
                5 -> e.putString("sortType", "size")
                6 -> e.putString("sortType", "type")
                7 -> e.putBoolean("showHidden", !prefs.getBoolean("showHidden", false))
            }
            e.apply()
            applyLiquidGlass()
            loadCurrentDirectory()
        }
    }

    private fun showOverflowPopup(anchor: View) {
        val actions = mutableListOf(
            com.zarchive.ios.glass.LiquidAction("Search", R.drawable.ic_search),
            com.zarchive.ios.glass.LiquidAction("View & Sort", R.drawable.ic_view_mode),
            com.zarchive.ios.glass.LiquidAction("Multi-select", R.drawable.ic_multiselect),
            com.zarchive.ios.glass.LiquidAction("Add to favorites", R.drawable.ic_sparkle),
            com.zarchive.ios.glass.LiquidAction("Settings", R.drawable.ic_settings),
            com.zarchive.ios.glass.LiquidAction("About", R.drawable.ic_info),
            com.zarchive.ios.glass.LiquidAction("Exit", R.drawable.ic_back, isDestructive = true)
        )
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, getString(R.string.app_name), actions) { which ->
            when (which) {
                0 -> showSearchDialog()
                1 -> showViewSortPopup(anchor)
                2 -> { multiSelectMode = true; updateContextBar() }
                3 -> saveFavorite(currentDir)
                4 -> startActivity(Intent(this, SettingsActivity::class.java))
                5 -> startActivity(Intent(this, AboutActivity::class.java))
                6 -> finishAffinity()
            }
        }
    }

    private fun showNavigationPopup() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val favs = prefs.getStringSet("favorites", emptySet()).orEmpty().toList()
        val sd = Environment.getExternalStorageDirectory()
        val entries = mutableListOf(
            "Device storage" to sd,
            "Download" to File(sd, "Download"),
            "Documents" to File(sd, "Documents"),
            "DCIM" to File(sd, "DCIM"),
            "Music" to File(sd, "Music"),
            "Root (/)" to File("/")
        )
        favs.forEach { entries.add("★ ${File(it).name}" to File(it)) }
        val actions = entries.map { (name, _) ->
            com.zarchive.ios.glass.LiquidAction(name, if (name.startsWith("★")) R.drawable.ic_sparkle else R.drawable.ic_folder)
        }
        com.zarchive.ios.glass.LiquidDialogHelper.showActionList(this, "Navigate", actions) { i ->
            browsingArchive = null
            currentDir = entries[i].second
            loadCurrentDirectory()
        }
    }

    private fun saveFavorite(dir: File) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val next = prefs.getStringSet("favorites", emptySet()).orEmpty().toMutableSet()
        next.add(dir.absolutePath)
        prefs.edit().putStringSet("favorites", next).apply()
        Toast.makeText(this, "Added to favorites", Toast.LENGTH_SHORT).show()
    }

    private fun openWithSystem(file: File) {
        runCatching {
            val uri: Uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }.onFailure { Toast.makeText(this, "No app found to open this file", Toast.LENGTH_SHORT).show() }
    }

    private fun shareFile(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("*/*").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                "Share ${file.name}"
            ))
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW && uri.scheme == "file") {
            uri.path?.let { p ->
                val f = File(p)
                if (f.exists() && f.isFile) showArchiveActionDialog(f)
            }
        }
    }

    private fun ensureStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                }
            }
        } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 200)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (fabExpanded) { toggleFabMenu(); return }
        if (selectedPaths.isNotEmpty()) {
            selectedPaths.clear(); multiSelectMode = false
            adapter.selectedPaths = selectedPaths; adapter.notifyDataSetChanged(); updateContextBar(); return
        }
        if (browsingArchive != null) {
            browsingArchive = null; loadCurrentDirectory(); return
        }
        val parent = currentDir.parentFile
        if (parent != null && parent.canRead()) {
            currentDir = parent; loadCurrentDirectory(); return
        }
        super.onBackPressed()
    }
}
