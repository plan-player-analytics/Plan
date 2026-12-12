import {
    createContext,
    PropsWithChildren,
    useContext,
    useEffect,
    useMemo,
    useState,
} from 'react';
import { useDataRequest } from './dataFetchHook';
import { fetchExtensionData } from '../service/serverService';
import { useAuth } from './authenticationHook';
import { ExtensionDataResponseContent } from '../dataHooks/model/extension/ExtensionData';
import { PlanError } from '../views/ErrorView';

type ServerExtensionContextValue = {
    extensionData: ExtensionDataResponseContent | undefined;
    extensionDataLoadingError: PlanError | undefined;
    proxy: boolean | undefined;
};

type ServerExtensionContextProviderProps = PropsWithChildren<{
    identifier: string;
    proxy?: boolean;
}>;

const ServerExtensionContext = createContext<
    ServerExtensionContextValue | undefined
>(undefined);

export const ServerExtensionContextProvider = ({
    identifier,
    proxy,
    children,
}: ServerExtensionContextProviderProps) => {
    const { hasPermission } = useAuth();
    const [extensionData, setExtensionData] = useState<
        ExtensionDataResponseContent | undefined
    >(undefined);
    const [extensionDataLoadingError, setExtensionDataLoadingError] = useState<
        PlanError | undefined
    >(undefined);

    const seePlugins = hasPermission(
        proxy ? 'page.network.plugins' : 'page.server.plugins',
    );
    const { data, loadingError } = useDataRequest<
        ExtensionDataResponseContent,
        [string]
    >(fetchExtensionData, [identifier], seePlugins);

    useEffect(() => {
        setExtensionData(data);
        setExtensionDataLoadingError(loadingError);
    }, [data, loadingError, setExtensionData, setExtensionDataLoadingError]);

    const sharedState = useMemo(() => {
        return { extensionData, extensionDataLoadingError, proxy };
    }, [extensionData, extensionDataLoadingError, proxy]);
    return (
        <ServerExtensionContext.Provider value={sharedState}>
            {children}
        </ServerExtensionContext.Provider>
    );
};

export const useServerExtensionContext = () => {
    const context = useContext(ServerExtensionContext);
    if (!context) {
        throw new Error(
            'useServerExtensionContext must be used within ServerExtensionContextProvider',
        );
    }
    return context;
};
