package com.wangzan101.mika.settings.ui.models

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wangzan101.mika.R
import com.wangzan101.mika.core.model.VideoModelOption
import com.wangzan101.mika.i18n.tr
import com.wangzan101.mika.settings.ProviderStore
import com.wangzan101.mika.settings.VideoChoice
import com.wangzan101.mika.settings.VideoProviders
import com.wangzan101.mika.settings.VideoSelection
import com.wangzan101.mika.settings.VideoSettings
import com.wangzan101.mika.settings.VideoSettingsState
import com.wangzan101.mika.settings.listVideoModels
import com.wangzan101.mika.ui.components.FooterNote
import com.wangzan101.mika.ui.components.GroupCard
import com.wangzan101.mika.ui.components.GroupLabel
import com.wangzan101.mika.ui.components.InputRow
import com.wangzan101.mika.ui.components.ListRow
import com.wangzan101.mika.ui.components.MikaButton
import com.wangzan101.mika.ui.components.MikaSwitch
import com.wangzan101.mika.ui.components.RadioRow
import com.wangzan101.mika.ui.theme.MikaTheme

/**
 * 设置 › 模型 › 视频模型:选服务商、模型、默认时长/画幅/清晰度、每任务最多几个;打开后才提供 video_generate。
 * 只列能生成视频的服务商([VideoProviders.compatible]);模型只从服务商清单点选(方舟 Models API / OpenAI 文档写明的 Sora),
 * 不提供手填,避免推理接入点或对话模型 ID 配错能力。
 */
@Composable
fun VideoModelScreen(store: ProviderStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { VideoSettings.get(context) }
    val state by settings.state.collectAsState()
    val providers by store.providers.collectAsState()
    val c = MikaTheme.colors
    var duration by remember { mutableStateOf(state.durationSec.toString()) }
    var maxPerTask by remember { mutableStateOf(state.maxPerTask.toString()) }
    var listed by remember { mutableStateOf<List<VideoModelOption>?>(null) }
    var listing by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val compatible = VideoProviders.compatible(providers)
    val selection = VideoProviders.resolve(state.choice, providers)
    val target = when (selection) {
        is VideoSelection.Ready -> selection.target
        is VideoSelection.NoModel -> selection.target
        else -> null
    }

    LaunchedEffect(target?.provider?.id, target?.backend?.id, refreshTick) {
        val t = target ?: run {
            listed = null
            listError = null
            listing = false
            return@LaunchedEffect
        }
        listing = true
        listError = null
        store.listVideoModels(t.provider, t.backend).fold(
            onSuccess = { options ->
                listed = options
                // 存着的不是清单里认得出的视频模型(旧手填、对话模型等):清掉,免得按错能力配
                val choice = settings.state.value.choice
                val current = choice?.model?.trim().orEmpty()
                if (choice != null && current.isNotEmpty() &&
                    options.none { it.id.equals(current, ignoreCase = true) }
                ) {
                    settings.setChoice(choice.copy(model = ""))
                }
            },
            onFailure = {
                listed = emptyList()
                listError = tr(R.string.video_models_load_failed)
            },
        )
        listing = false
    }

    Page(tr(R.string.role_video), onBack) {
        Text(tr(R.string.video_hint), Modifier.padding(top = 4.dp, bottom = 12.dp), fontSize = 14.5.sp, lineHeight = 22.sp, color = c.ink2)
        GroupCard {
            ListRow(
                null, tr(R.string.video_enable), tr(R.string.video_enable_note), first = true,
                trailing = { MikaSwitch(state.enabled, settings::setEnabled) },
            )
        }

        GroupLabel(tr(R.string.video_provider), Modifier.padding(top = 12.dp))
        if (selection is VideoSelection.Stale) FooterNote(tr(R.string.video_choice_stale))
        when {
            providers.isEmpty() -> FooterNote(tr(R.string.video_no_providers))
            compatible.isEmpty() -> FooterNote(tr(R.string.video_no_compatible, VideoProviders.presetLabels().joinToString(" / ")))
            else -> GroupCard {
                compatible.forEachIndexed { i, (p, backend) ->
                    RadioRow(
                        ModelsCopy.providerName(p), selected = target?.provider?.id == p.id, first = i == 0,
                        subtitle = p.baseUrl,
                        onClick = {
                            val keep = state.choice?.model?.takeIf { backend.recognizes(it) }.orEmpty()
                            settings.setChoice(VideoChoice(p.id, keep, backend.id))
                        },
                    )
                }
            }
        }

        val choice = state.choice
        if (target != null && choice != null) {
            val options = listed.orEmpty()
            val modelId = choice.model.trim()
            val preset = options.firstOrNull { it.id.equals(modelId, ignoreCase = true) }
            val caps = (selection as? VideoSelection.Ready)?.capabilities

            GroupLabel(tr(R.string.video_model_name), Modifier.padding(top = 12.dp))
            when {
                listing && listed == null -> FooterNote(tr(R.string.video_models_loading))
                listError != null -> FooterNote(listError!!)
                options.isEmpty() && !listing -> FooterNote(tr(R.string.video_models_empty))
                options.isNotEmpty() -> GroupCard {
                    options.forEachIndexed { i, option ->
                        RadioRow(
                            option.label,
                            selected = preset != null && preset.id.equals(option.id, ignoreCase = true),
                            onClick = { settings.setChoice(choice.copy(model = option.id)) },
                            subtitle = option.id,
                            first = i == 0,
                        )
                    }
                }
            }
            MikaButton(
                tr(R.string.video_models_refresh),
                onClick = { refreshTick++ },
                modifier = Modifier.padding(top = 8.dp),
                enabled = !listing,
            )
            if (modelId.isNotEmpty() && preset == null && !listing && listError == null && options.isNotEmpty()) {
                FooterNote(tr(R.string.video_model_unsupported))
            }

            GroupCard {
                InputRow(
                    tr(R.string.video_duration), duration,
                    onChange = {
                        duration = it
                        it.toIntOrNull()?.let { v -> settings.setDurationSec(v) }
                    },
                    placeholder = caps?.let { tr(R.string.video_duration_range, it.durations.first, it.durations.last) } ?: "5",
                    keyboard = KeyboardType.Number,
                    first = true,
                )
                InputRow(
                    tr(R.string.video_max_per_task), maxPerTask,
                    onChange = {
                        maxPerTask = it
                        it.toIntOrNull()?.let { v -> settings.setMaxPerTask(v.coerceIn(1, VideoSettingsState.MAX_PER_TASK_LIMIT)) }
                    },
                    placeholder = "1", keyboard = KeyboardType.Number,
                )
            }

            if (caps != null) {
                val aspect = state.aspect.takeIf { it in caps.aspects } ?: caps.aspects.first()
                val resolution = state.resolution.takeIf { it in caps.resolutions } ?: caps.resolutions.first()
                GroupLabel(tr(R.string.video_aspect))
                GroupCard {
                    caps.aspects.forEachIndexed { i, a ->
                        RadioRow(a, aspect == a, { settings.setAspect(a) }, first = i == 0)
                    }
                }
                GroupLabel(tr(R.string.video_resolution))
                GroupCard {
                    caps.resolutions.forEachIndexed { i, r ->
                        RadioRow(r, resolution == r, { settings.setResolution(r) }, first = i == 0)
                    }
                }
            }
        }

        FooterNote(tr(R.string.video_footer))
    }
}
