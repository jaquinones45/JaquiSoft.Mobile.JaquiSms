package com.jaquisoft.jaquisms.features.integrations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

@Composable
fun IntegrationGuideScreen(
    onBack: () -> Unit,
    viewModel: IntegrationGuideViewModel = hiltViewModel(),
) {
    val deviceId by viewModel.deviceId.collectAsStateWithLifecycle()
    val baseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val device = deviceId ?: "<DEVICE_ID>"

    DetailScaffold(
        title = stringResource(R.string.integrations_guide_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.integrations_guide_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            SectionCard(title = stringResource(R.string.integrations_guide_step_1)) {
                Text(
                    text = stringResource(R.string.integrations_guide_step_1_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                InfoRow(label = stringResource(R.string.integrations_api_url), value = baseUrl)
                InfoRow(label = stringResource(R.string.integrations_device_id), value = device)
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.integrations_guide_step_2)) {
                Text(
                    text = stringResource(R.string.integrations_guide_step_2_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                CodeBlock(
                    """
                    curl -X GET "$baseUrl/integrations/verify" \
                      -H "X-API-Key: <API_KEY>"
                    """.trimIndent(),
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.integrations_guide_step_3)) {
                Text(
                    text = stringResource(R.string.integrations_guide_step_3_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_js),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    const res = await fetch("$baseUrl/integrations/verify", {
                      headers: { "X-API-Key": process.env.JAQUISMS_API_KEY },
                    });
                    const data = await res.json();
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_python),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    import os, requests

                    response = requests.get(
                        "$baseUrl/integrations/verify",
                        headers={"X-API-Key": os.environ["JAQUISMS_API_KEY"]},
                        timeout=10,
                    )
                    data = response.json()
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_ts),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    type VerifyResponse = {
                      authenticated: boolean;
                      integrationName: string;
                      scopes: string[];
                      devices: { deviceId: string; name: string }[];
                    };

                    const response = await fetch("$baseUrl/integrations/verify", {
                      headers: { "X-API-Key": process.env.JAQUISMS_API_KEY! },
                    });
                    const data = (await response.json()) as VerifyResponse;
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_node),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    const axios = require("axios");

                    const { data } = await axios.get(
                      "$baseUrl/integrations/verify",
                      { headers: { "X-API-Key": process.env.JAQUISMS_API_KEY } },
                    );
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_nestjs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    import { HttpService } from "@nestjs/axios";
                    import { firstValueFrom } from "rxjs";

                    const { data } = await firstValueFrom(
                      this.http.get("$baseUrl/integrations/verify", {
                        headers: {
                          "X-API-Key": this.config.get<string>("JAQUISMS_API_KEY"),
                        },
                      }),
                    );
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_php),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    ${'$'}ch = curl_init("$baseUrl/integrations/verify");
                    curl_setopt_array(${'$'}ch, [
                        CURLOPT_RETURNTRANSFER => true,
                        CURLOPT_HTTPHEADER => [
                            "X-API-Key: " . getenv("JAQUISMS_API_KEY"),
                        ],
                    ]);
                    ${'$'}data = json_decode(curl_exec(${'$'}ch), true);
                    """.trimIndent(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.integrations_guide_csharp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CodeBlock(
                    """
                    using var http = new HttpClient();
                    http.DefaultRequestHeaders.Add(
                        "X-API-Key", Environment.GetEnvironmentVariable("JAQUISMS_API_KEY"));
                    var data = await http.GetFromJsonAsync<VerifyResponse>(
                        "$baseUrl/integrations/verify");
                    """.trimIndent(),
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.integrations_guide_send_title)) {
                Text(
                    text = stringResource(R.string.integrations_guide_send_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                CodeBlock(
                    """
                    curl -X POST "$baseUrl/sms/send" \
                      -H "X-API-Key: <API_KEY_WITH_SMS_SEND>" \
                      -H "Idempotency-Key: <UNIQUE_KEY>" \
                      -H "Content-Type: application/json" \
                      -d '{"deviceId": "$device", "phoneNumber": "+573001234567",
                           "message": "Hello from JaquiSMS"}'

                    curl "$baseUrl/sms/<MESSAGE_ID>" \
                      -H "X-API-Key: <API_KEY_WITH_SMS_READ>"

                    curl -X POST "$baseUrl/sms/<MESSAGE_ID>/cancel" \
                      -H "X-API-Key: <API_KEY_WITH_SMS_CANCEL>"
                    """.trimIndent(),
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.integrations_guide_security_title)) {
                Text(
                    text = stringResource(R.string.integrations_guide_security_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            PendingNotice(text = stringResource(R.string.integrations_guide_sms_pending))
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}