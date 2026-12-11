package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CharacterPresets
import com.example.data.HudSnapshot
import com.example.data.RadioStation
import com.example.data.UserProfile
import com.example.data.VehicleType
import com.example.data.WeaponType
import com.example.engine.LosSantoshWorld
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.WantedCrimson

private enum class PhoneApp {
    HOME,
    EYEFIND,
    CONTACTS,
    SNAPMATIC,
    CHARACTERS,
    RADIO,
    MAZE_BANK,
    GPS_SHOPS,
    CHEATS
}

private enum class EyefindSite(val url: String, val title: String, val accent: Color) {
    PORTAL("eyefind.ls", "Eyefind Search", CoastalTeal),
    LEGENDARY("legendarymotorsport.ls", "Legendary Motorsport", SunsetOrange),
    WARSTOCK("warstock-cache.ls", "Warstock Carry", WantedCrimson),
    AMMUNATION("ammunation.ls", "Ammu-Nation Online", SunsetGold),
    DYNASTY8("dynasty8.ls", "Dynasty 8 Real Estate", MoneyEmerald),
    BLEETER("bleeter.ls", "Bleeter Feed", ViceMagenta),
    WEAZEL("weazelnews.ls", "Weazel News Live", Color(0xFF38BDF8))
}

@Composable
fun SantoshPhoneOverlay(
    hud: HudSnapshot,
    cashBalance: Long,
    profile: UserProfile?,
    viewModel: GameViewModel,
    onCaptureSnapmatic: () -> Unit,
    onOpenMissions: () -> Unit,
    onOpenOnlineLobbies: () -> Unit,
    onOpenGraphicsSettings: () -> Unit,
    onOpenLifeGoals: () -> Unit,
    onClose: () -> Unit
) {
    var activeApp by remember { mutableStateOf(PhoneApp.HOME) }
    var activeSite by remember { mutableStateOf(EyefindSite.PORTAL) }

    BackHandler {
        if (activeApp != PhoneApp.HOME) {
            activeApp = PhoneApp.HOME
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        // Smartphone Frame
        Surface(
            color = ObsidianAsphalt,
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.94f)
                .border(2.5.dp, SunsetGold.copy(alpha = 0.78f), RoundedCornerShape(30.dp))
                .testTag("santosh_phone_frame")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Status Bar (explicit zero mobile data indicator)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSlate)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SANTOSH NET • 0 MB DATA",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoastalTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Creator: Rousan Habib • $$cashBalance",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetGold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (activeApp != PhoneApp.HOME) {
                            IconButton(
                                onClick = { activeApp = PhoneApp.HOME },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Phone home", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(36.dp).testTag("close_phone_button")
                        ) {
                            Icon(Icons.Filled.Close, "Close phone", tint = WantedCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Active App Screen
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E1626), ObsidianAsphalt)
                            )
                        )
                        .padding(12.dp)
                ) {
                    when (activeApp) {
                        PhoneApp.HOME -> PhoneHomeGrid(
                            hud = hud,
                            onSelectApp = { activeApp = it },
                            onOpenMissions = {
                                onClose()
                                onOpenMissions()
                            },
                            onOpenLobbies = {
                                onClose()
                                onOpenOnlineLobbies()
                            },
                            onOpenGraphics = {
                                onClose()
                                onOpenGraphicsSettings()
                            },
                            onOpenLifeGoals = {
                                onClose()
                                onOpenLifeGoals()
                            }
                        )
                        PhoneApp.EYEFIND -> EyefindBrowserScreen(
                            hud = hud,
                            site = activeSite,
                            onSelectSite = { activeSite = it },
                            viewModel = viewModel
                        )
                        PhoneApp.CONTACTS -> ContactsAppScreen(viewModel = viewModel, onDone = onClose)
                        PhoneApp.SNAPMATIC -> SnapmaticAppScreen(
                            viewModel = viewModel,
                            onCapture = onCaptureSnapmatic
                        )
                        PhoneApp.CHARACTERS -> CharactersAppScreen(
                            activeIndex = hud.activeCharacterIndex,
                            onSwitch = { idx ->
                                viewModel.simulation.switchCharacter(idx)
                                onClose()
                            }
                        )
                        PhoneApp.RADIO -> RadioAppScreen(
                            activeRadio = hud.activeRadio,
                            onSelect = { station -> viewModel.switchRadio(station) }
                        )
                        PhoneApp.MAZE_BANK -> MazeBankAppScreen(
                            cashBalance = cashBalance,
                            profile = profile,
                            hud = hud
                        )
                        PhoneApp.GPS_SHOPS -> GpsShopsAppScreen(
                            hud = hud,
                            onWarpToShop = { shop ->
                                synchronized(viewModel.simulation.stateLock) {
                                    viewModel.simulation.playerInVehicleId?.let { id ->
                                        viewModel.simulation.vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
                                    }
                                    viewModel.simulation.playerInVehicleId = null
                                    viewModel.simulation.playerX = shop.x
                                    viewModel.simulation.playerZ = shop.z + 4f
                                    viewModel.simulation.playerY = LosSantoshWorld.getGroundHeightWithRamps(shop.x, shop.z + 4f)
                                }
                                viewModel.showNotice("GPS Fast-Travel: ${shop.title}")
                                onClose()
                            }
                        )
                        PhoneApp.CHEATS -> CheatsAppScreen(
                            hud = hud,
                            viewModel = viewModel,
                            onDone = onClose
                        )
                    }
                }

                // Bottom iFruit Home Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSlate)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { activeApp = PhoneApp.EYEFIND }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.Language, "Eyefind Internet", tint = CoastalTeal, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { activeApp = PhoneApp.HOME }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.Home, "Phone Home", tint = SunsetGold, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = { activeApp = PhoneApp.SNAPMATIC }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.CameraAlt, "Snapmatic", tint = ViceMagenta, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneHomeGrid(
    hud: HudSnapshot,
    onSelectApp: (PhoneApp) -> Unit,
    onOpenMissions: () -> Unit,
    onOpenLobbies: () -> Unit,
    onOpenGraphics: () -> Unit,
    onOpenLifeGoals: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = ElevatedGlass,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, CoastalTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("iFRUIT • LOS SANTOSH OS", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
                Text(
                    "In-game Wi-Fi active — simulated local browser & camera use 0 MB phone data.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        val tiles = listOf(
            Triple("Internet", Icons.Filled.Public, CoastalTeal) to { onSelectApp(PhoneApp.EYEFIND) },
            Triple("Contacts", Icons.Filled.Contacts, MoneyEmerald) to { onSelectApp(PhoneApp.CONTACTS) },
            Triple("Snapmatic", Icons.Filled.CameraAlt, ViceMagenta) to { onSelectApp(PhoneApp.SNAPMATIC) },
            Triple("Missions", Icons.Filled.Flag, SunsetGold) to onOpenMissions,
            Triple("Online/Mic", Icons.Filled.Groups, Color(0xFF818CF8)) to onOpenLobbies,
            Triple("Maze Bank", Icons.Filled.AccountBalance, MoneyEmerald) to { onSelectApp(PhoneApp.MAZE_BANK) },
            Triple("Switch Trio", Icons.Filled.Person, SunsetOrange) to { onSelectApp(PhoneApp.CHARACTERS) },
            Triple("Radio FM", Icons.Filled.MusicNote, ViceMagenta) to { onSelectApp(PhoneApp.RADIO) },
            Triple("GPS Shops", Icons.Filled.ShoppingCart, CoastalTeal) to { onSelectApp(PhoneApp.GPS_SHOPS) },
            Triple("Cheats", Icons.Filled.Bolt, SunsetGold) to { onSelectApp(PhoneApp.CHEATS) },
            Triple("Graphics", Icons.Filled.Tune, CoastalTeal) to onOpenGraphics,
            Triple("Love & Aish", Icons.Filled.Favorite, ViceMagenta) to onOpenLifeGoals
        )

        tiles.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (meta, action) ->
                    val (label, icon, tint) = meta
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MidnightSlate)
                            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable(onClick = action)
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                            .testTag("phone_app_${label.lowercase().replace("/", "_")}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Text(
            text = "Now Playing: ${hud.activeRadio.title}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun EyefindBrowserScreen(
    hud: HudSnapshot,
    site: EyefindSite,
    onSelectSite: (EyefindSite) -> Unit,
    viewModel: GameViewModel
) {
    val bleeterPosts by viewModel.bleeterPosts.collectAsStateWithLifecycle()
    val ownedProperties by viewModel.ownedProperties.collectAsStateWithLifecycle()
    var bleetDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Simulated Browser URL Bar
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, site.accent, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Language, null, tint = site.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "https://${site.url}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("0 MB", style = MaterialTheme.typography.labelSmall, color = MoneyEmerald)
            }
        }

        // Quick Bookmarks Strip
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EyefindSite.entries.forEach { s ->
                val selected = s == site
                Surface(
                    color = if (selected) s.accent else MidnightSlate,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectSite(s) }
                ) {
                    Text(
                        text = s.url.substringBefore('.'),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ObsidianAsphalt else Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Simulated Website Content
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (site) {
                EyefindSite.PORTAL -> {
                    Text("EYEFIND.LS — LOS SANTOSH WEB", style = MaterialTheme.typography.titleMedium, color = CoastalTeal, fontWeight = FontWeight.Bold)
                    Text(
                        "Offline-simulated in-game internet created by Rousan Habib. Browse cars, military choppers, weapons, properties & Weazel News with zero mobile data!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    EyefindSite.entries.filter { it != EyefindSite.PORTAL }.forEach { target ->
                        Surface(
                            color = MidnightSlate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, target.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable { onSelectSite(target) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(target.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(target.url, style = MaterialTheme.typography.labelSmall, color = target.accent)
                                }
                                Text("OPEN →", style = MaterialTheme.typography.labelSmall, color = SunsetGold)
                            }
                        }
                    }
                }
                EyefindSite.LEGENDARY -> {
                    Text("LEGENDARY MOTORSPORT", style = MaterialTheme.typography.titleMedium, color = SunsetOrange, fontWeight = FontWeight.Bold)
                    listOf(VehicleType.BANSHEE, VehicleType.KURUMA, VehicleType.BATI, VehicleType.SANDKING).forEach { v ->
                        BrowserVehicleCard(v = v, onBuy = { viewModel.orderVehicleDelivery(v, v.priceCash) })
                    }
                }
                EyefindSite.WARSTOCK -> {
                    Text("WARSTOCK CACHE & CARRY", style = MaterialTheme.typography.titleMedium, color = WantedCrimson, fontWeight = FontWeight.Bold)
                    listOf(VehicleType.BUZZARD, VehicleType.RHINO, VehicleType.POLICE).forEach { v ->
                        BrowserVehicleCard(v = v, onBuy = { viewModel.orderVehicleDelivery(v, v.priceCash) })
                    }
                }
                EyefindSite.AMMUNATION -> {
                    Text("AMMU-NATION ONLINE", style = MaterialTheme.typography.titleMedium, color = SunsetGold, fontWeight = FontWeight.Bold)
                    WeaponType.entries.filter { it != WeaponType.FISTS }.forEach { w ->
                        Surface(
                            color = MidnightSlate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, SteelBorder, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(w.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("+${w.ammoPack} ammo • DMG ${w.damage.toInt()}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Button(
                                    onClick = { viewModel.buyWeapon(w) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt)
                                ) {
                                    Text("$${w.priceCash}")
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { viewModel.buySnacksAndArmor(350L) },
                        colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Shield, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("SUPER HEAVY ARMOR & MEDKIT ($350)")
                    }
                }
                EyefindSite.DYNASTY8 -> {
                    Text("DYNASTY 8 REAL ESTATE", style = MaterialTheme.typography.titleMedium, color = MoneyEmerald, fontWeight = FontWeight.Bold)
                    val listings = listOf(
                        Triple("eclipse_penthouse", "Eclipse Towers Penthouse", 25000L),
                        Triple("vinewood_villa", "Vinewood Hills Villa", 45000L),
                        Triple("vespucci_loft", "Vespucci Beachfront Loft", 14000L)
                    )
                    listings.forEach { (id, name, price) ->
                        val owned = id in ownedProperties
                        Surface(
                            color = MidnightSlate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, if (owned) MoneyEmerald else SteelBorder, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(if (owned) "OWNED DEED" else "Luxury 10-Car Garage", style = MaterialTheme.typography.labelSmall, color = if (owned) MoneyEmerald else TextSecondary)
                                }
                                Button(
                                    onClick = { viewModel.buyProperty(id, name, price) },
                                    enabled = !owned,
                                    colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt)
                                ) {
                                    Text(if (owned) "OWNED" else "$$price")
                                }
                            }
                        }
                    }
                }
                EyefindSite.BLEETER -> {
                    Text("BLEETER.LS SOCIAL", style = MaterialTheme.typography.titleMedium, color = ViceMagenta, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = bleetDraft,
                            onValueChange = { bleetDraft = it },
                            placeholder = { Text("Bleet to Los Santosh...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            viewModel.postBleeter(bleetDraft)
                            bleetDraft = ""
                        }) {
                            Text("POST")
                        }
                    }
                    bleeterPosts.forEach { (author, msg) ->
                        Surface(color = MidnightSlate, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("@$author", style = MaterialTheme.typography.labelSmall, color = ViceMagenta, fontWeight = FontWeight.Bold)
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                    }
                }
                EyefindSite.WEAZEL -> {
                    Text("WEAZEL NEWS • BREAKING", style = MaterialTheme.typography.titleMedium, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                    val headline = if (hud.wantedStars >= 3) {
                        "HIGH-SPEED PURSUIT IN ${hud.districtName.uppercase()}! LSPD ISSUES ${hud.wantedStars}-STAR ALERT!"
                    } else if (hud.isFlyingHeli) {
                        "UNIDENTIFIED CHOPPER SPOTTED OVER ${hud.districtName.uppercase()} AT ${hud.altitudeM}M!"
                    } else {
                        "Rousan Habib's Los Santosh booming — LS Customs & Ammu-Nation open 24/7 across all 7 districts!"
                    }
                    Surface(color = MidnightSlate, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(headline, style = MaterialTheme.typography.titleSmall, color = SunsetGold, fontWeight = FontWeight.Bold)
                            Text("Current District: ${hud.districtName}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Active Radio: ${hud.activeRadio.title}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserVehicleCard(v: VehicleType, onBuy: () -> Unit) {
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Color(v.colorRgb).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(v.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text("TOP ${(v.maxSpeed * 3.6f).toInt()} KM/H", style = MaterialTheme.typography.labelSmall, color = SunsetOrange)
            }
            Button(
                onClick = onBuy,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt)
            ) {
                Text("$${v.priceCash}")
            }
        }
    }
}

@Composable
private fun ContactsAppScreen(viewModel: GameViewModel, onDone: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("CONTACTS", style = MaterialTheme.typography.headlineSmall, color = MoneyEmerald)
        ContactCard(
            name = "Lester Crest",
            subtitle = "Remove Wanted Level ($500)",
            icon = Icons.Filled.LocalPolice,
            accent = WantedCrimson,
            onCall = {
                viewModel.callLesterClearWanted()
                onDone()
            }
        )
        ContactCard(
            name = "Johnny on the Spot (Mechanic)",
            subtitle = "Deliver Favorite Vehicle Nearby (FREE)",
            icon = Icons.Filled.DirectionsCar,
            accent = CoastalTeal,
            onCall = {
                viewModel.callMechanicDeliverRide()
                onDone()
            }
        )
        ContactCard(
            name = "Pegasus Lifestyle",
            subtitle = "Deliver Buzzard Attack Chopper ($1,000)",
            icon = Icons.Filled.RocketLaunch,
            accent = SunsetGold,
            onCall = {
                viewModel.callPegasusBuzzard()
                onDone()
            }
        )
    }
}

@Composable
private fun ContactCard(
    name: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onCall: () -> Unit
) {
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onCall)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Icon(Icons.Filled.Phone, "Call $name", tint = MoneyEmerald)
        }
    }
}

@Composable
private fun SnapmaticAppScreen(
    viewModel: GameViewModel,
    onCapture: () -> Unit
) {
    val photos by viewModel.snapmaticPhotos.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SNAPMATIC CAMERA", style = MaterialTheme.typography.headlineSmall, color = ViceMagenta)
        Text(
            "Captures 3D Los Santosh frames in-memory only — uses 0 MB device storage & 0 MB mobile data.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Button(
            onClick = onCapture,
            colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().testTag("snapmatic_capture_button")
        ) {
            Icon(Icons.Filled.CameraAlt, null)
            Spacer(Modifier.size(8.dp))
            Text("SNAP 3D PHOTO NOW")
        }

        if (photos.isEmpty()) {
            Text("No photos yet. Snap the skyline or your ride!", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } else {
            photos.forEach { photo ->
                Surface(
                    color = MidnightSlate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, SteelBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Image(
                            bitmap = photo.bitmap.asImageBitmap(),
                            contentDescription = photo.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Text("${photo.title} • ${photo.district}", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                    }
                }
            }
        }
    }
}

@Composable
private fun CharactersAppScreen(activeIndex: Int, onSwitch: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("GTA TRIO SWITCHER", style = MaterialTheme.typography.headlineSmall, color = SunsetOrange)
        CharacterPresets.trio.forEach { char ->
            val selected = char.index == activeIndex
            Surface(
                color = if (selected) ElevatedGlass else MidnightSlate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, if (selected) SunsetGold else SteelBorder, RoundedCornerShape(14.dp))
                    .clickable { onSwitch(char.index) }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${char.name} ${if (selected) "(ACTIVE)" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(char.shirtRgb),
                        fontWeight = FontWeight.Bold
                    )
                    Text(char.role, style = MaterialTheme.typography.bodySmall, color = Color.White)
                    Text("Ride: ${char.signatureVehicle.displayName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun RadioAppScreen(activeRadio: RadioStation, onSelect: (RadioStation) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("RADIO STATIONS", style = MaterialTheme.typography.headlineSmall, color = ViceMagenta)
        RadioStation.entries.forEach { station ->
            val selected = station == activeRadio
            Surface(
                color = if (selected) ViceMagenta.copy(alpha = 0.25f) else MidnightSlate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (selected) ViceMagenta else SteelBorder, RoundedCornerShape(12.dp))
                    .clickable { onSelect(station) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(station.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(station.genre, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (selected) Text("ON AIR", style = MaterialTheme.typography.labelSmall, color = SunsetGold)
                }
            }
        }
    }
}

@Composable
private fun MazeBankAppScreen(cashBalance: Long, profile: UserProfile?, hud: HudSnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("MAZE BANK OF LOS SANTOSH", style = MaterialTheme.typography.headlineSmall, color = MoneyEmerald)
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, MoneyEmerald, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("AVAILABLE BALANCE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text("$$cashBalance", style = MaterialTheme.typography.displaySmall, color = MoneyEmerald, fontWeight = FontWeight.Bold)
                Text("Account Holder: ${profile?.displayName ?: "Driver"}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                Text("Missions Passed: ${profile?.missionsCompleted ?: 0}", style = MaterialTheme.typography.bodySmall, color = SunsetGold)
                Text("District: ${hud.districtName}", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
            }
        }
    }
}

@Composable
private fun GpsShopsAppScreen(
    hud: HudSnapshot,
    onWarpToShop: (com.example.data.ShopLocation) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("GPS & SHOPS", style = MaterialTheme.typography.headlineSmall, color = CoastalTeal)
        LosSantoshWorld.shops.forEach { shop ->
            val dist = LosSantoshWorld.distance2D(hud.playerX, hud.playerZ, shop.x, shop.z).toInt()
            Surface(
                color = MidnightSlate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(shop.type.markerColorRgb).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .clickable { onWarpToShop(shop) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(shop.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${shop.subtitle} • ${dist}m", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    OutlinedButton(onClick = { onWarpToShop(shop) }) {
                        Text("GO")
                    }
                }
            }
        }
    }
}

@Composable
private fun CheatsAppScreen(
    hud: HudSnapshot,
    viewModel: GameViewModel,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("1-999-SANTOSH CHEAT DIALER", style = MaterialTheme.typography.headlineSmall, color = SunsetGold)
        Text(
            "Classic GTA 5 cheat codes for Los Santosh — zero data used.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        CheatRow(
            code = "1-999-SKYFALL",
            desc = "High-Altitude Parachute Drop",
            accent = CoastalTeal
        ) {
            viewModel.simulation.triggerSkyfallDrop()
            onDone()
        }
        CheatRow(
            code = "1-999-HIGHEX",
            desc = if (hud.explosiveAmmoCheat) "Explosive Rounds: ACTIVE (Tap to Disable)" else "Explosive Rounds: OFF (Tap to Enable)",
            accent = WantedCrimson
        ) {
            viewModel.simulation.toggleExplosiveAmmoCheat()
        }
        CheatRow(
            code = "1-999-RAPIDGT",
            desc = "Spawn Banshee GT Supercar Nearby",
            accent = SunsetOrange
        ) {
            viewModel.simulation.spawnOrderedVehicle(VehicleType.BANSHEE)
            onDone()
        }
        CheatRow(
            code = "1-999-LAWYERUP",
            desc = "Clear All Wanted Stars",
            accent = Color(0xFF38BDF8)
        ) {
            viewModel.simulation.lesterClearWanted()
            onDone()
        }
        CheatRow(
            code = "1-999-TURTLE",
            desc = "Max Health, Armor & Stamina",
            accent = MoneyEmerald
        ) {
            viewModel.simulation.refillSnacksAndArmor()
            onDone()
        }
        CheatRow(
            code = "1-999-BIGSCORE",
            desc = "Start The Big Score Finale ($150,000)",
            accent = SunsetGold
        ) {
            viewModel.simulation.launchBigScoreFinale()
            onDone()
        }
    }
}

@Composable
private fun CheatRow(
    code: String,
    desc: String,
    accent: Color,
    onDial: () -> Unit
) {
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .clickable(onClick = onDial)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(code, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            Text("DIAL", style = MaterialTheme.typography.labelSmall, color = SunsetGold, fontWeight = FontWeight.Bold)
        }
    }
}

