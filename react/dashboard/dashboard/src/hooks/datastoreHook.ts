import { useCallback, useState } from 'react';

type DataStoreKey = PropertyKey | Function;

type DataStore = {
    dataByMethod: Record<PropertyKey, unknown>;
    lastUpdateByMethod: Record<PropertyKey, unknown>;
    currentlyUpdatingMethods: Record<PropertyKey, boolean>;
};

const getMethodKey = (method: DataStoreKey): PropertyKey =>
    typeof method === 'function' ? method.toString() : method;

const getTimestamp = (data: unknown): unknown => {
    if (
        typeof data !== 'object' ||
        data === null ||
        !('timestamp' in data)
    ) {
        return undefined;
    }
    return data.timestamp;
};

export const useDataStore = () => {
    const [datastore] = useState<DataStore>({
        dataByMethod: {},
        lastUpdateByMethod: {},
        currentlyUpdatingMethods: {},
    });

    const storeData = useCallback(
        (method: DataStoreKey, data: unknown) => {
            const key = getMethodKey(method);
            const hadPrevious = Boolean(datastore.dataByMethod[key]);
            if (data) {
                datastore.lastUpdateByMethod[key] = getTimestamp(data);
                datastore.dataByMethod[key] = data;
            }
            return hadPrevious;
        },
        [datastore],
    );

    const getLastUpdate = useCallback(
        (method: DataStoreKey) => {
            return datastore.lastUpdateByMethod[getMethodKey(method)];
        },
        [datastore],
    );

    const getData = useCallback(
        (method: DataStoreKey) => {
            return datastore.dataByMethod[getMethodKey(method)];
        },
        [datastore],
    );

    const isCurrentlyUpdating = useCallback(
        (method: DataStoreKey) => {
            return Boolean(
                datastore.currentlyUpdatingMethods[getMethodKey(method)],
            );
        },
        [datastore],
    );

    const setAsUpdating = useCallback(
        (method: DataStoreKey) => {
            datastore.currentlyUpdatingMethods[getMethodKey(method)] = true;
        },
        [datastore],
    );

    const finishUpdate = useCallback(
        (method: DataStoreKey) => {
            delete datastore.currentlyUpdatingMethods[getMethodKey(method)];
        },
        [datastore],
    );

    const isSomethingUpdating = useCallback(() => {
        return (
            datastore &&
            Boolean(
                Object.values(datastore.currentlyUpdatingMethods).filter(
                    Boolean,
                ).length,
            )
        );
    }, [datastore]);

    return {
        storeData,
        getLastUpdate,
        getData,
        isCurrentlyUpdating,
        isSomethingUpdating,
        setAsUpdating,
        finishUpdate,
    };
};
