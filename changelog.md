# Changelog

## Current development version (V2.5.0-SNAPSHOT)

Compatibility: **Eclipse Dataspace Connector v0.18.2**

### New Features

### Bugfixes

### Miscellaneous

* Updated FA³ST to 2.0.0, AAS4J to 3.0.1
* Updated Tractus-X to 0.14.0-SNAPSHOT (built against EDC 0.18.2)
    * The `legacy-data-plane-signaling` backport replaces EDC 0.18's new flow controllers on the control-plane launchers, so PULL transfers work again without a consumer-side data plane
    * `DataplaneSelfRegistrationExtension` (data-plane-aas) registers the embedded data plane with its participant context id, which EDC 0.18 requires for catalog distributions and data plane selection

## V2.4.0

Compatibility: **Eclipse Dataspace Connector v0.18.2**

### New Features

* **GitHub Packages publishing**
    * All `extensions/*` modules are published to GitHub Packages under the group `de.fraunhofer.iosb.ilt.dataspace`.
    * Snapshots publish on every push to `main`; releases publish on `v*` tags.
    * Consumer setup instructions (Gradle and Maven) added to `README.md`.
* Add **Hercules** compatibility
    * With config `edc.aas.hercules.enabled=true`, the extension will register only submodels without metadata and use the HTTP data plane.
    * Also, added a new sample: `/samples/hercules`, providing a close-to-complete deployment of an MX-Port Hercules.
        * This of course is only for testing/demo purposes
    * With config `edc.aas.hercules.dtr.url`, a Digital Twin Registry will be registered as a dataset.
      * Access policy is defined with `edc.aas.hercules.dtr.accessPolicyPath` or `edc.aas.hercules.dtr.accessPolicyId`
      * Usage policy is defined with `edc.aas.hercules.dtr.usagePolicyPath` or `edc.aas.hercules.dtr.usagePolicyId`
* **Multiple policy bindings per AAS element**
    * A single AAS element can now be registered with multiple access/usage policy combinations; each combination yields
      a distinct EDC asset, contract definition and self-description extension.
    * The `policyBindings` array in the service JSON may now contain multiple entries sharing the same `referredElement`.
* **Configurable data address properties**
    * Policy bindings now accept an optional `dataAddressProperties` map; these properties are merged onto the
      mapper-generated data address, with binding-provided properties taking precedence on key conflict.
    * This allows overriding or extending the data address (e.g. HTTP method, headers) per binding without changing the
      AAS service configuration.
* **DSP Client PULL-Support**
    * The old `extensions/control-plane/client` extension was replaced by the new `extensions/control-plane/dsp-client`.
    * The DSP client now supports only PULL transfers. It will return an EDR once negotiation and transfer-start succeeded
    * A single `POST /api/v1/dspclient/negotiate` request now fetches the provider catalog, negotiates a contract,
      starts the PULL transfer and returns the EDR; accepted policy definitions are managed via new CRUD endpoints.
    * Configuration moved to the `edc.client.dsp.*` namespace: `edc.client.dsp.policy.accepted.all` (replaces
      `edc.client.acceptAllProviderOffers`), `edc.client.dsp.timeout.negotiation` (replaces
      `edc.client.waitForAgreementTimeout`) and `edc.client.dsp.timeout.transfer` (replaces
      `edc.client.waitForTransferTimeout`); `edc.client.acceptedPolicyDefinitionsPath` was removed.
    * See [here](./extensions/control-plane/dsp-client/README.md) for the updated API and configuration.
    * Added extensive unit and integration tests (fake catalog/negotiation/transfer services, full-flow checks
      including the returned EDR).
* **Provider launcher now supports HttpData-PULL transfers**
    * The launcher ships the Tractus-X data-plane proxy and public API v2 and seeds an RSA key pair into the vault at
      startup, enabling consumer-pull transfers with EDRs (`edc.provider.seed.proxy.token=true`).
    * The internally started FA³ST service is now configured via `fa3st-config.json`; AAS data is served via the HTTP
      data plane (`edc.aas.useAasDataPlane=False`).

### Bugfixes

* Fixed loading/deserializing default access / contract policies
* Fixed build goal by including duplicate files
* Fixed aas4j 2.0.2 compatibility: updated AAS namespace from 3/0 to 3/1 to match `@IRI` annotations
* Excluded `fa3st.starter` fat-jar from `fa3st.client` transitive dependencies to prevent old aas4j 1.0.x classes from shadowing aas4j-model 2.0.2 on the compile classpath
* Fixed `ConfigurationController` to reject unknown configuration keys with `InvalidRequestException`
* Fixed all 146+ Javadoc warnings across 34 files
* Removed the broken `ENV EDC_FS_CONFIG=$EDC_FS_CONFIG` line from the launcher Dockerfile (no such build argument
  exists, so it always expanded to an empty value)

### Miscellaneous

* **Package rename**: all source code moved from `de.fraunhofer.iosb` to `de.fraunhofer.iosb.ilt.dataspace`.
  The Maven groupId changed accordingly. `de.fraunhofer.iosb.ilt.faaast.*` (FA³ST library) imports are untouched.
* Asset IDs now include a binding-specific suffix so that multiple bindings for the same element produce distinct
  assets. Existing assets get new IDs on upgrade, causing a one-time remove/add churn on the first synchronization
  cycle; re-register the affected services to apply the new IDs.
* Updated `SUPPORTED_AAS_VERSION` from `3.0` to `3.1` to match aas4j 2.0.2; AAS registry endpoint interface short
  names now use `AAS-3.1` / `SUBMODEL-3.1`.
* **Build pipeline optimization**
    * `edc-build` plugin is now applied only to `extensions/*` modules via the `buildsrc.java-library` convention
      plugin, instead of globally. Launchers and samples no longer inherit `maven-publish`, signing, or other
      publishing conventions.
    * Cleaned up `libs.versions.toml`: removed 3 unused library entries, removed the `[plugins]` section,
      consolidated JUnit version entries, and moved inline plugin versions to `[versions]`.
    * Removed redundant `java-library` and `useJUnitPlatform()` declarations from `buildsrc.java-library.gradle.kts`
      — `edc-build` handles both.
    * Checkstyle is now wired up with `misc/checkstyle/checkstyle.xml` for all modules; `CustomImportOrder` and
      `GenericWhitespace` checks disabled (Spotless already enforces import order and whitespace formatting).
    * Added `org.gradle.caching=true` to `gradle.properties` for build-cache reuse across tasks and CI jobs.
    * Remove `mavenLocal` added by `edc-build` at project level to prevent stale local POMs (e.g. FA³ST snapshots
      with unresolved properties) from overriding remote snapshot resolution.
    * `dockerize` task now depends on `build` to satisfy Gradle's implicit-dependency validation when
      checkstyle and sourcesJar tasks are present on launcher projects.
    * Removed all `./gradlew clean` calls from CI composite actions; Gradle's incremental build cache now survives
      between system test scripts and build steps, dramatically reducing CI time.
    * PR workflow now uses `concurrency: cancel-in-progress` to cancel stale runs and `paths-ignore` to skip
      doc-only changes.
    * PR workflow split into two parallel jobs (`build`, `system-tests`) for faster feedback.
* **Java 21**
    * The build now requires JDK 21: Gradle Java toolchains are pinned to 21 and compilation uses `--release 21`.
    * All CI workflows were updated from JDK 17 to JDK 21.
* **System tests are now Docker-based**
    * The provider and standalone system tests boot the connectors as Docker containers built from the launcher
      sources instead of running them on the host via Gradle; the compose stacks include an ephemeral dev-mode
      HashiCorp Vault. This removes the launcher build-file patching (and possible `build.gradle.kts.bak` leftovers)
      of the previous test setup.
    * Gradle task `testSystemProvider` was replaced by `testSystemProviderDockerized`; the `testSystem` chain is now
      `testSystemProviderDockerized` → `testSystemAasDataPlane` → `testSystemStandalone`.
    * Each system test now keeps its own configuration and expected resources (`config/`, `resources/`,
      `docker-compose.yaml`) under its `system-tests/<test>` directory.
* Updated Gradle wrapper to 9.9.2

## V2.3.0

Compatibility: **Eclipse Dataspace Connector v0.17.0**

### New Features

* **Selective AAS metadata**
    * Users can now configure which AAS metadata is to be exposed in the catalog and (if enabled) self-description
    * Configuration key: `edc.aas.exposedFields`
    * Example: `edc.aas.exposedFields=HasSemantics/semanticId,Reference/keys,Reference/type,Key/type,Key/value`
        * This will only expose the semanticId of an object (if available)
    * By default, the following metadata is exposed: `id, semanticId, idShort, description, displayName`
* **Redesign of Self-Description**
    * Self-Description is now AAS-conformant: An AAS environment containing EDC Asset IDs as AAS extension elements
* **Synchronization via FA³ST Events**
    * When starting a FA³ST service internally, the extension subscribes to its MessageBus instead of polling for
      updates
    * This results in lower CPU load, lower network load and quicker reaction to AAS structure/metadata changes
* **Restructured project**
    * Use extensions/, launchers/, samples/ structure from upstream/other related projects
    * Use libs.versions.toml to manage dependencies
    * Use base build.gradle.kts to manage common elements such as maven repository
* **Standalone Feature**
    * The extension can now be deployed **alongside** a running control-plane (and data-plane)
    * Previously, deployment was only possible by adding the extension dependency to the control-plane's build file
    * Now, the extension can be supplied with the edc-connector-client to communicate with the control-plane over its
      mgmt API
* **Selective AAS registration**
    * Now, individual elements of an AAS can be selected to be registered
    * Also, customized policies per element can be assigned (if not, default policy is used)
        * Only the selected elements are synchronized
            * Selection is provided via "service" json-object
                * referredElement is a Reference Chain to the selected element within the service
                * accessPolicyId (nullable) is the access policy definition ID (already existing in EDC)
                * usagePolicyId (nullable) is the usage/contract policy definition ID (already existing in EDC)
                * ```json
                  {
                    "url": "http://localhost:12345/api/v3.0",
                    "authenticationMethod": {
                        "type": "api-key",
                        "keyName": "x-api-key",
                        "keyValue": "password"
                    },
                    "policyBindings": [
                        {
                            "referredElement": "[ModelRef](Submodel)https://example.com/ids/Submodel/1234_5678_9012_3456",
                            "accessPolicyId": "dbc58fc7-9d1f-49ed-9299-8a513943408c",
                            "usagePolicyId": "dbc58fc7-9d1f-49ed-9299-8a513943408c"
                        },
                        {
                           "referredElement": "[ModelRef](AssetAdministrationShell)https://example.com/ids/AssetAdministrationShell/8713_3322_8055_2940"
                        }
                    ]
                  }
          ```
* Added tractus-x example configurations to showcase compatibility
* AAS DataPlane is now optional
    * Configuration variable `edc.aas.useAasDataPlane`, default value `False`
    * Use cases:
        * Better integration into existing EDC deployments
        * Use existing Http DataPlane
        * If there is no need for proxy functionality like ProxyMethod or ProxyBody to trigger AAS operations
* Add namespaces to registered AAS elements' properties using admin-shell.io namespacing

### Bugfixes

* NPE on transfer terminated signal when transferring data to the extension
* Set docker-compose extension versions to "latest"

### Miscellaneous

* Secrets like api keys for authentication are now stored in the vault
* **Added system tests**
* Separated control-plane parts from data-plane parts to allow for distributed deployment scenarios
* Updated internal FA³ST Service to version v1.3.0
* Updated and tested compatibility to EDC version v0.15.0 (due to breaking changes)

## V2.2.0

This version is compatible to **Eclipse Dataspace Connector v0.10.0**

**New Features**

* AAS registries (spec, example) can now be registered at the extension.
    * Add a FA³ST Registry / AAS registry by URL
    * The extension reads the shell-/submodel-descriptors and registers assets for their endpoints
    * The information (id, idShort, ...) displayed in the self-description comes only from the registry itself, the
      service behind the endpoint is not queried
    * When a contract is negotiated for one of those elements, the endpoint provided by the
      shell-/submodel-descriptor
      is used as data source for the data transfer
* Add AAS Authentication schemes
    * If an external AAS service/registry needs authentication, this can be configured when registering the
      service/registry at the extension
    * example: `{ "type":"basic", "username": "admin", "password": "administrator" }`
* A client can invoke AAS operations on a provider AAS after negotiating a contract with the linked asset
    * See example in postman collection (in the client directory)

**Bugfixes**

* Null-checks in various files
* The synchronization of the EDC AssetIndex/ContractStore to the AAS services/registries is updated to a pipeline
  architecture.
* The extension does not use custom AAS models for internal persistence any longer
    * Instead, the nested structure of the AAS environment is now stored in an 'environment asset'.
        * This asset is kept by the extension for the self-description
        * Its elements are added to the assetIndex (and contractStore/policyDefinitionStore)
    * On AAS environment updates, this nested asset is updated and these updates are propagated to the EDC components as
      described above.
    * This makes the extension not rely on custom data classes which can be invalidated through an update of AAS or EDC
    * It also makes (de)serialization of AAS environments easier
* Removed custom dependency injection because of transitive dependency issue from FA³ST service
    * This was in `example/build.gradle.kts`
* Added tests
* Wrapped some raw return values with Result, StreamResult etc.

**Miscellaneous**

* Important: URLs for an AAS Service / Registry must now be provided fully until the /shells, /submodels and
  /concept-descriptions endpoints
    * Until last version, ´/api/v3.0´ was appended to the access URL of each AAS service/registry.
    * Now, a URL must be provided such that appending /shells, /submodels and /concept-descriptions yields the
      respective resources.

## V2.1.2

This version is compatible to **Eclipse Dataspace Connector v0.8.0**

* This version mainly fixed some issues with Windows hostname resolving (127.0.0.1 vs. localhost)
* Also, a docker-hub deployment was added

## V2.1.1

This version is compatible to **Eclipse Dataspace Connector v0.8.0**

**New Features**

* Dynamically building AAS access URLs using Reference Chains [Submodel x, Collection y, Element z], a concept from AAS
  the specification
* Accepting self-signed certificates now
  optional (`edc.dataplane.aas.acceptOwnSelfSignedCertificates`, `edc.dataplane.aas.acceptAllSelfSignedCertificates`)
* SubmodelElementList is now a model element inside the SelfDescription (AASv3 change)
* Synchronizer rate can now be changed at runtime via configuration updates (time unit still in seconds)

* New extension: data-plane-aas
    * Provides custom AAS data source and data sink
    * Communicate with AAS over AASDataAddress (see above, reference chains)
    * Allow communication with AAS with self-signed TLS certificates (configurable)
    * Use default EdcHttpClient if not self-signed

**Bugfixes**

* Adding external AAS services with self-signed certificates using configuration value edc.aas.remoteAASLocation is now
  possible
* Unregistering an external AAS service no longer throws IllegalArgumentException
* DataTransfer with AAS DataSource no longer throws IOException: closed
* Test runs on Microsoft's OS no longer fail
* Update older docker example files to support new version of extension

**Miscellaneous**

* In the development version, HTTP Push data transfer to AAS services with self-signed certificates is possible
    * This is only for testing
    * Will be removed in release version
    * Only works if the provider "knows" the consumer AAS service
* EDC4AAS extension now uses EDC monitor directly instead of wrapping it with custom logger
* Since the AAS model parsing got more complex, it was extracted out of the AAS agent
* Added tests for self-signed certificate retriever

## V2.0.0

This version is compatible to **Eclipse Dataspace Connector v0.6.2**

**New Features**

* Support of **Eclipse Dataspace Connector v0.6.2**
* **AAS was updated to model V3**
* Option to offer Submodels instead of all SubmodelElements.

**Bugfixes**

* Allow data transfer with self-signed certificates (FA³ST DataSource)

**Miscellaneous**

* Update postman requests
* !Change API port for self-description to 8281/9291 in examples!

## V1.0.0-alpha5

This version is compatible to **Eclipse Dataspace Connector v0.4.1**

**New Features**

* Support of **Eclipse Dataspace Connector v0.4.1**
* Extracted automated client negotiation into own extension (/client)

**Bugfixes**

* Fix: Case where submodels not offered by provider
* Fix: Wrong nested submodelCollectionElement URLs
* Fix: Empty catalog response handling

**Miscellaneous**

* Update postman requests
* Cleanup and fix response values
* Update docker example's java version

## V1.0.0-alpha4

This version is compatible to **Eclipse Dataspace Connector v0.3.0**

**New Features**

* Support of **Eclipse Dataspace Connector v0.3.0**

**Bugfixes**

* Fix typo in postman request

**Miscellaneous**

* Update changelog.md, README.md

## V1.0.0-alpha3

This version is compatible to **Eclipse Dataspace Connector v0.0.1-Milestone 8**

**New Features**

* Support of **Eclipse Dataspace Connector v0.0.1-Milestone 8**

* Client Service
    * Add custom HTTP endpoints for data transfers
* Add TLS/SSL config files
    * Allows HTTPS communication between EDCs with non-self-signed certificates

**Bugfixes**

* Postman collection
    * Fix some old requests
* ContractDefinitions created by extension
    * Validity was set to max float value, is now set to 1 year (default)
* Dependencies
    * Add data flow controller dependency
* Remove waiting for dataTransfer when specifying a custom data transfer target address
* Remove initial AAS service synchronization delay on connector startup
* Config
    * Allow communication with DataDashboard (added to all configs except debug config)
* Synchronizer
    * Extract AAS-EDC synchronizer to new class
* AAS service
    * Prefer explicit service port to port inside AAS service configuration file
* Uploading accepted contracts required another dependency
* Update metamodel version

**Miscellaneous**

* Add missing license headers
* Client
    * Reuse contractAgreements when available
* Clean up configuration class
* Improve test coverage
* Add missing license headers

## V1.0.0-alpha2

This version is compatible to **Eclipse Dataspace Connector v0.0.1-Milestone 7**

**New Features**

* Client Service
    * Add functionality for automatically negotiating and requesting data from a provider EDC
        * On automatic negotiation, provider contractOffers are matched against a set of own contractOffers (
          acceptedContractOffers)
        * Provider data is sent to a specific client HTTP endpoint using a new authentication key for each transaction (
          derived from the agreementId)
    * Add functionality for manually
        * fetching a set of provider contractOffers for a provider asset,
        * negotiating a contract with a provider using a contractOffer, returning an agreementId or an error message,
        * getting data of a negotiated contract from a provider.

**Bugfixes**

* CustomAuthenticationRequestFilter
    * No requests were filtered when self-description was exposed by config

## V1.0.0-alpha

This version is compatible to **Eclipse Dataspace Connector v0.0.1-Milestone 6**

**New Features**

* Custom AuthenticationRequestFilter
    * Requests to the extension are now intercepted by a request filter
    * Requests to all endpoints except `/api/selfDescription` require authentication
    * The authentication method is defined within the launcher's build file. In the example launcher, a mocked identity
      and access management service is used: `_org.eclipse.edc:iam-mock_`
    * Available authentication methods are defined by the EDC. For further information see the EDCs
      AuthenticationServices and AuthenticationRequestFilters.

* Configuration value "exposeSelfDescription"
    * Set to _False_ to not expose the extension's self-descriptions
    * Default value is _True_

**Bugfixes**

* FaaastServiceManager
    * When booting with FA³ST config
        * Only boot up if HTTP endpoint is provided
* Forwarding requests to an AAS service
    * Forwarding POST/DELETE requests used HTTP PUT method
* Handling of HTTP status code from AAS service
    * Incorrect return values were assumed on client side
* Synchronization
    * SubmodelElements were not checked by synchronization
    * Also, submodels with modified submodelElements were reloaded into the AssetIndex & ContractDefinitionStore
        * Contract agreements were no longer valid because of this
