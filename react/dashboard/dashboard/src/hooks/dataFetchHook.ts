import { useEffect, useMemo, useState } from 'react';
import { useNavigation } from './navigationHook';
import { useDataStore } from './datastoreHook';
import { useMetadata } from './metadataHook';
import { staticSite } from '../service/backendConfiguration';

import type { PlanResponse } from '../service/PlanResponse';
import type { PlanError } from '../views/ErrorView';

type TimestampFields = {
    timestamp?: number;
    timestampF?: string;
};

type DataRequestResult<TData> = {
    data: TData | undefined;
    loadingError: PlanError | undefined;
};

const getTimestampFields = (data: unknown): TimestampFields => {
    if (typeof data !== 'object' || data === null) return {};

    return {
        timestamp:
            'timestamp' in data && typeof data.timestamp === 'number'
                ? data.timestamp
                : undefined,
        timestampF:
            'timestampF' in data && typeof data.timestampF === 'string'
                ? data.timestampF
                : undefined,
    };
};

export const useDataRequest = <TData, TParameters extends unknown[]>(
    fetchMethod: (
        updateRequested: number,
        ...parameters: TParameters
    ) => Promise<PlanResponse<TData>>,
    parameters: TParameters,
    shouldRequest?: boolean,
): DataRequestResult<TData> => {
    const [data, setData] = useState<TData>();
    const [loadingError, setLoadingError] = useState<PlanError>();
    const { updateRequested, finishUpdate } = useNavigation();
    const metadata = useMetadata();
    const refreshBarrierMs = metadata.loaded
        ? metadata.refreshBarrierMs
        : undefined;
    const datastore = useDataStore();

    /*eslint-disable react-hooks/exhaustive-deps */
    useEffect(() => {
        if (shouldRequest !== undefined && !shouldRequest) {
            setData(undefined);
            return;
        }
        datastore.setAsUpdating(fetchMethod);
        const handleResponse = (
            json: TData | undefined,
            error: PlanError | undefined,
            skipOldData: boolean,
            timeout: number,
        ) => {
            if (json) {
                const { timestamp, timestampF } = getTimestampFields(json);
                if (!staticSite && timestamp) {
                    // Data has timestamp, the data may come from cache
                    const acceptedTimestamp =
                        timestamp + (refreshBarrierMs || 15000);
                    if (acceptedTimestamp < updateRequested) {
                        // Request again, received data was too old
                        setTimeout(() => {
                            void fetchMethod(
                                new Date().getTime(),
                                ...parameters,
                            ).then(({ data: json, error }) => {
                                handleResponse(
                                    json,
                                    error,
                                    true,
                                    timeout >= 12000 ? timeout : timeout * 2,
                                );
                            });
                        }, timeout);
                    } else {
                        // Received data was new enough to be shown
                        setData(json);
                        datastore.storeData(fetchMethod, json);
                        datastore.finishUpdate(fetchMethod);
                        finishUpdate(
                            timestamp,
                            timestampF ?? '',
                            datastore.isSomethingUpdating(),
                        );
                    }

                    if (!skipOldData) {
                        // Old data is shown on first pass, further passes skip old data.
                        setData(json);
                        datastore.storeData(fetchMethod, json);
                        finishUpdate(
                            timestamp ?? 0,
                            timestampF ?? '',
                            datastore.isSomethingUpdating(),
                        );
                    }
                } else {
                    // Response data is not cached, no timestamp, show it immediately
                    setData(json);
                    datastore.finishUpdate(fetchMethod);
                    finishUpdate(
                        timestamp ?? 0,
                        timestampF ?? '',
                        datastore.isSomethingUpdating(),
                    );
                }
            } else if (error) {
                console.warn(error);
                datastore.finishUpdate(fetchMethod);
                const isObject =
                    error?.data !== null &&
                    typeof error?.data === 'object' &&
                    !Array.isArray(error?.data);
                if (isObject) {
                    setLoadingError({
                        ...error,
                        ...error.data,
                        data: undefined,
                    });
                } else {
                    setLoadingError(error);
                }
                finishUpdate(
                    0,
                    'Error: ' + error.message,
                    datastore.isSomethingUpdating(),
                );
            }
        };

        void fetchMethod(updateRequested, ...parameters).then(
            ({ data: json, error }) => {
                handleResponse(json, error, false, 1000);
            },
        );
    }, [
        fetchMethod,
        parameters.length,
        ...parameters,
        updateRequested,
        refreshBarrierMs,
        shouldRequest,
    ]);
    /* eslint-enable react-hooks/exhaustive-deps */

    return useMemo(() => {
        return { data, loadingError };
    }, [data, loadingError]);
};
