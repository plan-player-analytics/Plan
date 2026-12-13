import {
    createContext,
    PropsWithChildren,
    useCallback,
    useContext,
    useEffect,
    useMemo,
    useState,
} from 'react';
import { randomUuid } from '../../util/uuid';
import { fetchPlayerJoinAddresses } from '../../service/serverService.js';
import { useNavigation } from '../navigationHook';
import { usePreferences } from '../preferences/preferencesHook';
import { useTranslation } from 'react-i18next';
import { PlayerJoinAddresses } from '../../dataHooks/model/PlayerJoinAddresses';
import { PlanError } from '../../views/ErrorView';
import { AddressGroup } from '../model/Preferences';

type JoinAddressListContextValue = {
    list: AddressGroup[];
    add: () => Promise<void>;
    remove: (index: number) => Promise<void>;
    replace: (replacement: AddressGroup, index: number) => Promise<void>;
    allAddresses: Array<string | PlanError | undefined>;
    playerAddresses: PlayerJoinAddresses['joinAddressByPlayer'];
};

type JoinAddressListContextProviderProps = PropsWithChildren<{
    identifier?: string;
    loadIndividualAddresses?: boolean;
    isAllowed?: boolean;
}>;

const JoinAddressListContext = createContext<
    JoinAddressListContextValue | undefined
>(undefined);

export const JoinAddressListContextProvider = ({
    identifier,
    children,
    loadIndividualAddresses,
    isAllowed,
}: JoinAddressListContextProviderProps) => {
    const { t } = useTranslation();
    const { updateRequested } = useNavigation();
    const { preferencesLoaded, getKeyedPreference, setSomePreferences } =
        usePreferences();
    const [list, setList] = useState<AddressGroup[]>([]);

    const updateList = useCallback(
        async (newValue: AddressGroup[]) => {
            setList(newValue);
            const joinAddressPreferences = getKeyedPreference('joinAddresses');
            const userPreferences = {
                joinAddresses: joinAddressPreferences ?? {},
            };
            userPreferences.joinAddresses[identifier ?? 'network'] = newValue;
            await setSomePreferences(userPreferences);
        },
        [setList, getKeyedPreference, setSomePreferences, identifier],
    );

    useEffect(() => {
        if (preferencesLoaded && !list.length) {
            const joinAddressPreferences = getKeyedPreference('joinAddresses');
            const value = joinAddressPreferences?.[identifier ?? 'network'];
            if (value?.length) {
                setList(value);
            }
        }
    }, [list, setList, preferencesLoaded, getKeyedPreference]);

    const add = useCallback(async () => {
        await updateList([
            ...list,
            {
                name: t('html.label.addressGroup').replace(
                    '{{n}}',
                    String(list.length + 1),
                ),
                addresses: [],
                uuid: randomUuid(),
            },
        ]);
    }, [updateList, list]);
    const remove = useCallback(
        async (index: number) => {
            await updateList(list.filter((f, i) => i !== index));
        },
        [updateList, list],
    );
    const replace = useCallback(
        async (replacement: AddressGroup, index: number) => {
            const newList = [...list];
            newList[index] = replacement;
            await updateList(newList);
        },
        [updateList, list],
    );

    const [allAddresses, setAllAddresses] = useState<
        Array<string | PlanError | undefined>
    >([]);
    const [playerAddresses, setPlayerAddresses] =
        useState<PlayerJoinAddresses['joinAddressByPlayer']>(undefined);
    const loadAddresses = useCallback(async () => {
        if (!isAllowed) return;
        const { data, error } = await fetchPlayerJoinAddresses(
            updateRequested,
            identifier,
            !loadIndividualAddresses,
        );
        setAllAddresses(data?.joinAddresses || [error]);
        setPlayerAddresses(data?.joinAddressByPlayer);
    }, [setAllAddresses, identifier, updateRequested, isAllowed]);
    useEffect(() => {
        void loadAddresses();
    }, [loadAddresses]);

    const sharedState = useMemo(() => {
        return { list, add, remove, replace, allAddresses, playerAddresses };
    }, [list, add, remove, replace, allAddresses, playerAddresses]);
    return (
        <JoinAddressListContext.Provider value={sharedState}>
            {children}
        </JoinAddressListContext.Provider>
    );
};

export const useJoinAddressListContext = () => {
    const context = useContext(JoinAddressListContext);
    if (!context) {
        throw new Error(
            'useJoinAddressListContext must be used within JoinAddressListContextProvider',
        );
    }
    return context;
};
