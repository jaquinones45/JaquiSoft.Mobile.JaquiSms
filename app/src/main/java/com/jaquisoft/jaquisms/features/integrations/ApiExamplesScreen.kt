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
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

@Composable
fun ApiExamplesScreen(
    onBack: () -> Unit,
    viewModel: DeveloperDocsViewModel = hiltViewModel(),
) {
    val baseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val deviceId by viewModel.deviceId.collectAsStateWithLifecycle()
    val device = deviceId ?: "<DEVICE_ID>"

    DetailScaffold(title = stringResource(R.string.examples_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.examples_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            ExampleSection(title = stringResource(R.string.example_curl)) {
                """
                curl -X POST "$baseUrl/sms/send" \
                  -H "X-API-Key: ${'$'}JAQUISMS_API_KEY" \
                  -H "Idempotency-Key: demo-001" \
                  -H "Content-Type: application/json" \
                  -d '{"deviceId": "$device", "phoneNumber": "+573001234567",
                       "message": "Hola desde JaquiSMS", "externalId": "order-42"}'
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_node)) {
                """
                const res = await fetch("$baseUrl/sms/send", {
                  method: "POST",
                  headers: {
                    "X-API-Key": process.env.JAQUISMS_API_KEY,
                    "Idempotency-Key": "demo-001",
                    "Content-Type": "application/json",
                  },
                  body: JSON.stringify({
                    deviceId: "$device",
                    phoneNumber: "+573001234567",
                    message: "Hola desde JaquiSMS",
                    externalId: "order-42",
                  }),
                });
                if (!res.ok) throw new Error(await res.text());
                const { messageId, status } = await res.json();
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_nestjs)) {
                """
                import { HttpService } from "@nestjs/axios";
                import { firstValueFrom } from "rxjs";

                const { data } = await firstValueFrom(
                  this.http.post(
                    "$baseUrl/sms/send",
                    {
                      deviceId: "$device",
                      phoneNumber: "+573001234567",
                      message: "Hola desde JaquiSMS",
                    },
                    {
                      headers: {
                        "X-API-Key": this.config.get<string>("JAQUISMS_API_KEY"),
                        "Idempotency-Key": crypto.randomUUID(),
                      },
                    },
                  ),
                );
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_js)) {
                """
                const axios = require("axios");

                const { data } = await axios.post(
                  "$baseUrl/sms/send",
                  {
                    deviceId: "$device",
                    phoneNumber: "+573001234567",
                    message: "Hola desde JaquiSMS",
                  },
                  {
                    headers: {
                      "X-API-Key": process.env.JAQUISMS_API_KEY,
                      "Idempotency-Key": "demo-001",
                    },
                  },
                );
                console.log(data.messageId, data.status);
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_python)) {
                """
                import os, requests

                response = requests.post(
                    "$baseUrl/sms/send",
                    headers={
                        "X-API-Key": os.environ["JAQUISMS_API_KEY"],
                        "Idempotency-Key": "demo-001",
                    },
                    json={
                        "deviceId": "$device",
                        "phoneNumber": "+573001234567",
                        "message": "Hola desde JaquiSMS",
                    },
                    timeout=10,
                )
                response.raise_for_status()
                data = response.json()
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_php)) {
                """
                ${'$'}ch = curl_init("$baseUrl/sms/send");
                curl_setopt_array(${'$'}ch, [
                    CURLOPT_POST => true,
                    CURLOPT_RETURNTRANSFER => true,
                    CURLOPT_HTTPHEADER => [
                        "X-API-Key: " . getenv("JAQUISMS_API_KEY"),
                        "Idempotency-Key: demo-001",
                        "Content-Type: application/json",
                    ],
                    CURLOPT_POSTFIELDS => json_encode([
                        "deviceId" => "$device",
                        "phoneNumber" => "+573001234567",
                        "message" => "Hola desde JaquiSMS",
                    ]),
                ]);
                ${'$'}data = json_decode(curl_exec(${'$'}ch), true);
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_csharp)) {
                """
                using var http = new HttpClient();
                http.DefaultRequestHeaders.Add(
                    "X-API-Key", Environment.GetEnvironmentVariable("JAQUISMS_API_KEY"));
                http.DefaultRequestHeaders.Add("Idempotency-Key", Guid.NewGuid().ToString());

                var body = JsonContent.Create(new
                {
                    deviceId = "$device",
                    phoneNumber = "+573001234567",
                    message = "Hola desde JaquiSMS",
                });
                var response = await http.PostAsync("$baseUrl/sms/send", body);
                response.EnsureSuccessStatusCode();
                var data = await response.Content.ReadFromJsonAsync<SendResponse>();
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_java)) {
                """
                HttpClient client = HttpClient.newHttpClient();
                String payload = "{\"deviceId\": \"$device\", "
                    + "\"phoneNumber\": \"+573001234567\", "
                    + "\"message\": \"Hola desde JaquiSMS\"}";
                HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("$baseUrl/sms/send"))
                    .header("X-API-Key", System.getenv("JAQUISMS_API_KEY"))
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
                HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());
                """.trimIndent()
            }

            ExampleSection(title = stringResource(R.string.example_verify)) {
                """
                import { createHmac, timingSafeEqual } from "node:crypto";

                export function verifyJaquiSmsWebhook(
                  rawBody: string,
                  headers: Record<string, string | undefined>,
                  secret: string,
                ): boolean {
                  const eventId = headers["x-jaquisms-event-id"];
                  const deliveryId = headers["x-jaquisms-delivery-id"];
                  const timestamp = headers["x-jaquisms-timestamp"];
                  const signature = headers["x-jaquisms-signature"];
                  if (!eventId || !deliveryId || !timestamp || !signature) return false;

                  const expected = "v1=" + createHmac("sha256", secret)
                    .update(`${'$'}{timestamp}.${'$'}{eventId}.${'$'}{deliveryId}.${'$'}{rawBody}`)
                    .digest("hex");
                  const a = Buffer.from(expected);
                  const b = Buffer.from(signature);
                  return a.length === b.length && timingSafeEqual(a, b);
                }
                """.trimIndent()
            }

            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.examples_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun ExampleSection(title: String, code: () -> String) {
    SectionCard(title = title) {
        CodeBlock(code())
    }
    Spacer(Modifier.height(Spacing.md))
}