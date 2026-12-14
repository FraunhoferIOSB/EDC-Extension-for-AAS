/*
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 */

plugins {
    id("buildsrc.application")
}

dependencies {
    // ---- CONTROL PLANE ----
    runtimeOnly(libs.edc.controlplane.base.bom)
    runtimeOnly(project(":extensions:control-plane:dsp-client"))
    runtimeOnly(libs.edc.management.api.configuration) // auth for mgmt api
    runtimeOnly(libs.edc.configuration.filesystem)
    runtimeOnly(libs.edc.auth.tokenbased)
    runtimeOnly(libs.edc.auth.configuration)
    runtimeOnly(libs.edc.iam.mock) // DefaultParticipantIdExtraction
    runtimeOnly(libs.edc.api.core) // ApiAuthenticationRegistry
    runtimeOnly(project(":launchers:aas-data-plane")) { // data-plane (including AAS data-plane)
        // This requires edc.dpf.selector.url which we don't need here as the dataplane is running in the same instance
        // as the control-plane.
        exclude("org.eclipse.edc", "data-plane-selector-client")
        exclude("org.eclipse.edc", "vault-hashicorp")
        // Replaced by DataplaneSelfRegistrationExtension (data-plane-aas), which attaches the participant context id
        exclude("org.eclipse.edc", "data-plane-self-registration")
    }
    runtimeOnly(libs.tx.edc.legacy.data.plane.signaling) // pulls PULL transfers through without a consumer data plane
}

configurations.configureEach {
    // EDC 0.18.2 requires a data plane for every transfer process, which terminates ProxyHttpData pull transfers
    // with "No dataplane found" on this consumer. The Tractus-X backport of the legacy data plane signaling flow
    // restores the EDC 0.17 behavior; upstream's new flow controllers must stay off the classpath.
    exclude("org.eclipse.edc", "data-plane-signaling")
    exclude("org.eclipse.edc", "data-plane-signaling-core")
    exclude("org.eclipse.edc", "data-plane-signaling-oauth2")
    exclude("org.eclipse.edc", "transfer-data-plane-signaling")
}
