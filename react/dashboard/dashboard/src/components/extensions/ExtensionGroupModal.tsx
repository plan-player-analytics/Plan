import React from 'react';
import { Col, Modal, Row } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import { ExtensionData } from '../../dataHooks/model/extension/ExtensionData';
import { useExtensionGroupData } from '../../dataHooks/useExtensionGruopData';
import { useCurrentServer } from '../../hooks/useCurrentServer';
import { ExtensionCardContent } from './ExtensionCard';
import { ChartLoader } from '../navigation/Loader';
import { ErrorViewBody, PlanError } from '../../views/ErrorView';
import ModalCloseButton from '../input/button/ModalCloseButton';
import ErrorBoundary from '../ErrorBoundary';
import { computeLayoutWidths } from '../../dataHooks/model/extension/ExtensionLayoutWidths';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';
import { faSearch, faUsers } from '@fortawesome/free-solid-svg-icons';
import { staticSite } from '../../service/backendConfiguration';
import ActionButton from '../input/button/ActionButton';
import { CardSection } from '../cards/CardSection';

export type SelectedGroup = {
    pluginName: string;
    providerName: string;
    groupName: string;
};

type ModalProps = {
    selectedGroup: SelectedGroup;
    openQuery?: () => void;
    hide: boolean;
    onHide: () => void;
};

export const ExtensionGroupModal = ({
    selectedGroup,
    openQuery,
    hide,
    onHide,
}: ModalProps) => {
    const { t } = useTranslation();
    const { serverUUID } = useCurrentServer();
    const { pluginName, providerName, groupName } = selectedGroup;

    return (
        <Modal
            id='extension-group-modal'
            show
            onHide={onHide}
            size='xl'
            scrollable>
            <Modal.Header>
                <Modal.Title>
                    <FontAwesomeIcon icon={faUsers} /> {groupName}
                </Modal.Title>
                {!staticSite && openQuery && (
                    <ActionButton
                        className='ms-2'
                        title={t('html.query.title.text')}
                        onClick={openQuery}>
                        <FontAwesomeIcon icon={faSearch} />{' '}
                        {t('html.label.query')}
                    </ActionButton>
                )}
                <ModalCloseButton onClick={onHide} />
            </Modal.Header>
            {!hide && (
                <Modal.Body style={{ padding: 0, overflowX: 'hidden' }}>
                    <ErrorBoundary
                        fallbackFunction={(error) => (
                            <ErrorViewBody error={error as PlanError} />
                        )}>
                        <React.Suspense fallback={<ChartLoader />}>
                            {serverUUID && (
                                <ExtensionGroupModalData
                                    server={serverUUID}
                                    groupName={groupName}
                                    pluginName={pluginName}
                                    providerName={providerName}
                                    noDataText={t('generic.noData')}
                                />
                            )}
                        </React.Suspense>
                    </ErrorBoundary>
                </Modal.Body>
            )}
        </Modal>
    );
};

type ModalDataProps = {
    server: string;
    groupName: string;
    pluginName: string;
    providerName: string;
    noDataText: string;
};

const ExtensionGroupModalData = ({
    server,
    groupName,
    pluginName,
    providerName,
    noDataText,
}: ModalDataProps) => {
    const { data } = useExtensionGroupData(
        server,
        groupName,
        pluginName,
        providerName,
    );
    const extensions = data as ExtensionData[];

    if (extensions.length === 0) {
        return (
            <CardSection>
                <p>{noDataText}</p>
            </CardSection>
        );
    }

    extensions.forEach(
        (extension) => (extension.widths = computeLayoutWidths(extension)),
    );

    return (
        <Row>
            {extensions.map((extension) => (
                <Col
                    key={extension.extensionInformation.pluginName}
                    className='extension-wrapper'>
                    <ExtensionCardContent
                        extension={extension}
                        groupName={groupName}
                    />
                </Col>
            ))}
        </Row>
    );
};
