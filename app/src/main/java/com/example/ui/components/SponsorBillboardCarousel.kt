package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SponsorBanner
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SponsorBillboardCarousel(
    sponsors: List<SponsorBanner>,
    modifier: Modifier = Modifier
) {
    val activeSponsors = remember(sponsors) { sponsors.filter { it.active } }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier.fillMaxWidth().testTag("sponsor_billboard_carousel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Campaign, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                Text("SPONSOR BILLBOARD", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
            }
            if (activeSponsors.size > 1) {
                Text("LIVE CAROUSEL", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
            }
        }

        if (activeSponsors.isEmpty()) {
            FireGlowCard(
                isActive = false,
                glowColor = NeonEmber,
                containerColor = SurfaceElevated,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(Modifier.fillMaxWidth()) {
                    FireShimmerSweep(modifier = Modifier.matchParentSize())
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FireLivePulseBadge(label = "SPONSOR SLOT OPEN", color = GoldAccent)
                        Text("Feature Your Brand Here", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Admins can add sponsor banners, taglines, and links from Admin Console → Sponsor Billboard.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { activeSponsors.size })

            LaunchedEffect(activeSponsors.size, pagerState.currentPage, pagerState.isScrollInProgress) {
                if (activeSponsors.size > 1 && !pagerState.isScrollInProgress) {
                    delay(3500L)
                    val nextPage = (pagerState.currentPage + 1) % activeSponsors.size
                    pagerState.animateScrollToPage(nextPage, animationSpec = tween(550))
                }
            }

            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val sponsor = activeSponsors[page]
                val bitmap = remember(sponsor.imageBase64) { ImageUtils.base64ToImageBitmap(sponsor.imageBase64) }
                val hasValidLink = sponsor.linkUrl.startsWith("http://") || sponsor.linkUrl.startsWith("https://")

                val bannerModifier = if (bitmap != null) {
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .aspectRatio(bitmap.aspectRatioClamped(minRatio = 1.15f, maxRatio = 2.6f))
                        .heightIn(min = 132.dp, max = 230.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                }

                FireGlowCard(
                    isActive = true,
                    glowColor = NeonEmber,
                    containerColor = BgObsidian,
                    cornerRadius = 16.dp,
                    onClick = if (hasValidLink) {
                        { runCatching { uriHandler.openUri(sponsor.linkUrl) } }
                    } else null,
                    modifier = bannerModifier
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = sponsor.brandName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(BgObsidian)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                BgObsidian.copy(alpha = 0.20f),
                                                BgObsidian.copy(alpha = 0.15f),
                                                BgObsidian.copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(SurfaceElevated, BgObsidian, SurfaceDark)
                                        )
                                    )
                            )
                        }
                        FireShimmerSweep(modifier = Modifier.fillMaxSize())

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = NeonEmber,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        sponsor.badgeText.ifBlank { "OFFICIAL SPONSOR" }.uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = BgObsidian,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                if (hasValidLink) {
                                    Icon(
                                        Icons.Default.OpenInNew,
                                        contentDescription = "Open Sponsor Link",
                                        tint = NeonEmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    sponsor.brandName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sponsor.tagline.isNotBlank()) {
                                    Text(
                                        sponsor.tagline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GoldAccent,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeSponsors.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(activeSponsors.size) { index ->
                        val selected = pagerState.currentPage == index
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) NeonEmber else BorderSlate,
                            animationSpec = tween(250),
                            label = "dot"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (selected) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    }
}
