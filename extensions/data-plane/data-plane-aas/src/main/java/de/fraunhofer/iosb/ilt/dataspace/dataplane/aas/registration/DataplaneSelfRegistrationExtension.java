/*
 * Copyright (c) 2021 Fraunhofer IOSB, eine rechtlich nicht selbstaendige
 * Einrichtung der Fraunhofer-Gesellschaft zur Foerderung der angewandten
 * Forschung e.V.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *     http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.fraunhofer.iosb.ilt.dataspace.dataplane.aas.registration;

import org.eclipse.edc.connector.dataplane.selector.spi.DataPlaneSelectorService;
import org.eclipse.edc.connector.dataplane.selector.spi.instance.DataPlaneInstance;
import org.eclipse.edc.connector.dataplane.spi.edr.EndpointDataReferenceServiceRegistry;
import org.eclipse.edc.connector.dataplane.spi.pipeline.PipelineService;
import org.eclipse.edc.connector.dataplane.spi.provision.ResourceDefinitionGeneratorManager;
import org.eclipse.edc.runtime.metamodel.annotation.Extension;
import org.eclipse.edc.runtime.metamodel.annotation.Inject;
import org.eclipse.edc.runtime.metamodel.annotation.Setting;
import org.eclipse.edc.spi.EdcException;
import org.eclipse.edc.spi.system.ServiceExtension;
import org.eclipse.edc.spi.system.ServiceExtensionContext;
import org.eclipse.edc.spi.system.health.HealthCheckResult;
import org.eclipse.edc.spi.system.health.HealthCheckService;
import org.eclipse.edc.spi.system.health.LivenessProvider;
import org.eclipse.edc.spi.system.health.ReadinessProvider;
import org.eclipse.edc.spi.system.health.StartupStatusProvider;
import org.eclipse.edc.spi.types.domain.transfer.FlowType;
import org.eclipse.edc.web.spi.configuration.context.ControlApiUrl;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toSet;
import static org.eclipse.edc.spi.types.domain.transfer.FlowType.PULL;
import static org.eclipse.edc.spi.types.domain.transfer.FlowType.PUSH;


/**
 * Registers the data plane of this runtime at the control plane (embedded or remote, depending on the configured
 * {@link DataPlaneSelectorService}).
 * <p>
 * Functionally equivalent to EDC's {@code data-plane-self-registration} extension, which must be excluded from the
 * launchers of this repository. This variant additionally attaches the runtime's participant context id to the
 * registered {@link DataPlaneInstance}: EDC's flow controllers and the catalog dataset resolver look up data plane
 * instances scoped by the participant context of the requesting asset ({@code ParticipantResource
 * .queryByParticipantContextId}). Instances registered without such an id are invisible to those lookups, which would
 * result in catalogs without distribution information and failing data plane selection on transfers.
 * </p>
 */
@Extension(DataplaneSelfRegistrationExtension.NAME)
public class DataplaneSelfRegistrationExtension implements ServiceExtension {

    public static final boolean DEFAULT_SELF_UNREGISTRATION = false;
    public static final String NAME = "AAS Dataplane Self Registration";
    public static final String EDC_PARTICIPANT_CONTEXT_ID = "edc.participant.context.id";
    public static final String EDC_PARTICIPANT_ID = "edc.participant.id";
    public static final String ANONYMOUS_PARTICIPANT = "anonymous";

    @Setting(description = "Enable data-plane un-registration at shutdown (not suggested for clustered environments)", defaultValue = DEFAULT_SELF_UNREGISTRATION +
            "", key = "edc.data.plane.self.unregistration")
    private boolean selfUnregistration;

    @Setting(description = "Configures the participant context id for the single participant runtime", key = EDC_PARTICIPANT_CONTEXT_ID, required = false)
    private String participantContextId;

    @Setting(description = "Configures the participant id this runtime is operating on behalf of. Used as fallback for the participant context " +
            "id if not explicitly configured", key = EDC_PARTICIPANT_ID, defaultValue = ANONYMOUS_PARTICIPANT)
    private String participantId;

    private final AtomicBoolean isRegistered = new AtomicBoolean(false);
    private final AtomicReference<String> registrationError = new AtomicReference<>("Data plane self registration not complete");

    @Inject
    private DataPlaneSelectorService dataPlaneSelectorService;

    @Inject
    private ControlApiUrl controlApiUrl;

    @Inject
    private PipelineService pipelineService;

    @Inject
    private EndpointDataReferenceServiceRegistry endpointDataReferenceServiceRegistry;

    @Inject
    private HealthCheckService healthCheckService;

    @Inject
    private ResourceDefinitionGeneratorManager resourceDefinitionGeneratorManager;

    private ServiceExtensionContext context;


    @Override
    public String name() {
        return NAME;
    }


    @Override
    public void initialize(ServiceExtensionContext context) {
        this.context = context;
    }


    @Override
    public void start() {
        var transferTypes = Stream.concat(
                toTransferTypes(PULL, endpointDataReferenceServiceRegistry.supportedDestinationTypes(), endpointDataReferenceServiceRegistry.supportedResponseTypes()),
                toTransferTypes(PUSH, pipelineService.supportedSinkTypes(), endpointDataReferenceServiceRegistry.supportedResponseTypes()));

        var instance = DataPlaneInstance.Builder.newInstance()
                .id(context.getComponentId())
                .url(controlApiUrl.get().toString() + "/v1/dataflows")
                .allowedSourceTypes(pipelineService.supportedSourceTypes())
                .allowedSourceTypes(resourceDefinitionGeneratorManager.sourceTypes())
                .allowedTransferType(transferTypes.collect(toSet()))
                .destinationProvisionTypes(resourceDefinitionGeneratorManager.destinationTypes())
                .participantContextId(resolveParticipantContextId())
                .build();

        var check = new DataPlaneHealthCheck();
        healthCheckService.addReadinessProvider(check);
        healthCheckService.addLivenessProvider(check);
        healthCheckService.addStartupStatusProvider(check);

        var monitor = context.getMonitor().withPrefix("DataPlaneSelfRegistration");
        monitor.debug("Initiate data plane registration. Participant context: " + resolveParticipantContextId());
        dataPlaneSelectorService.register(instance)
                .onSuccess(it -> {
                    monitor.debug("data plane registered to control plane");
                    isRegistered.set(true);
                })
                .onFailure(f -> registrationError.set(f.getFailureDetail()))
                .orElseThrow(f -> new EdcException("Cannot register data plane to the control plane: " + f.getFailureDetail()));
    }


    @Override
    public void shutdown() {
        if (selfUnregistration) {
            dataPlaneSelectorService.unregister(context.getComponentId())
                    .onSuccess(it -> context.getMonitor().debug("data plane successfully unregistered"))
                    .onFailure(failure -> context.getMonitor().severe("error during data plane de-registration. %s: %s"
                            .formatted(failure.getReason(), failure.getFailureDetail())));
        }
    }


    private String resolveParticipantContextId() {
        return participantContextId != null && !participantContextId.isBlank()
                ? participantContextId
                : participantId;
    }


    private @NotNull Stream<String> toTransferTypes(FlowType flowType, Set<String> types, Set<String> responseTypes) {
        var transferTypes = types.stream().map(it -> "%s-%s".formatted(it, flowType));
        return Stream.concat(transferTypes, responseTypes.stream().flatMap(responseType -> types.stream().map(it -> "%s-%s-%s".formatted(it, flowType, responseType))));
    }


    private class DataPlaneHealthCheck implements LivenessProvider, ReadinessProvider, StartupStatusProvider {

        @Override
        public HealthCheckResult get() {
            return HealthCheckResult.Builder.newInstance()
                    .component(NAME)
                    .success(isRegistered.get(), registrationError.get())
                    .build();
        }
    }
}
