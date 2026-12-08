import { createContext, PropsWithChildren, useContext } from 'react';

const ExtensionPluginNameContext = createContext<string | undefined>(
    undefined,
);

type Props = PropsWithChildren<{
    pluginName: string;
}>;

export const ExtensionPluginNameContextProvider = ({
    pluginName,
    children,
}: Props) => (
    <ExtensionPluginNameContext.Provider value={pluginName}>
        {children}
    </ExtensionPluginNameContext.Provider>
);

export const useExtensionPluginNameContext = () =>
    useContext(ExtensionPluginNameContext);
